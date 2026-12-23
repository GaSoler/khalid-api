# ADR 007: Rotação atômica do refresh token e commit da revogação por reuso

- Status: aceito

## Contexto
O refresh token é rotacionado a cada uso. Se um token já revogado aparece de novo, ele pode ter sido roubado, e a resposta correta é derrubar todas as sessões do usuário. Duas requisições simultâneas com o mesmo token não podem ambas ter sucesso.

## Decisão
A rotação é uma única transação em READ COMMITTED (padrão do Postgres):

1. Busca pelo hash. Inexistente ou expirado: 401 e nada é revogado.
2. `UPDATE refresh_tokens SET revoked_at = now, replaced_by = :novo WHERE id = :id AND revoked_at IS NULL`. Uma linha afetada: insere o token novo na mesma transação.
3. Zero linhas (já estava revogado, ou perdeu a corrida): reuso. Revoga todos os tokens ativos do usuário e incrementa `auth.refresh.reuse.detected`.

Na corrida, a segunda transação bloqueia no lock da linha, reavalia o WHERE depois do commit da primeira e recebe zero linhas. Por isso o token recém-emitido pela vencedora também é revogado (já está commitado quando a perdedora executa o passo 3).

O método do service devolve um resultado (`Rotated` ou `Rejected` com o motivo) em vez de lançar exceção. Uma exceção faria rollback e desfaria a revogação por reuso; devolvendo o resultado, a transação commita e o controller monta o 401 depois. `REQUIRES_NEW` foi descartado: seguraria duas conexões por requisição num pool de 10 e seria ignorado em chamada dentro do mesmo bean.

`replaced_by` é FK `DEFERRABLE INITIALLY DEFERRED` (o token antigo aponta para o novo antes de ele existir) e `ON DELETE SET NULL` (a limpeza agendada apaga expirados em qualquer ordem).

## Consequências
- Duas abas renovando ao mesmo tempo, ou uma resposta de refresh perdida na rede, contam como reuso e deslogam o usuário. Mitigação no front: refresh serializado entre abas (Web Locks API).
- Se o contador `auth.refresh.reuse.detected` subir sem sinal de ataque, o gatilho do ADR 006 (janela de tolerância) dispara.
- Logout revoga só o token atual; reapresentar um token revogado por logout também é tratado como reuso.
