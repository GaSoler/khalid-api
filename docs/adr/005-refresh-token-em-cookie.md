# ADR 005: Access token JWT em header, refresh token opaco em cookie httpOnly

- Status: aceito

## Contexto
SPA e API no mesmo site. O token de longa duração não pode ficar acessível ao JavaScript.

## Decisão
- Access token: JWT RS256, 15 min, no header `Authorization: Bearer`. Chaves por configuração, com `kid`, JWKS em `/.well-known/jwks.json`; a API valida com a chave pública local.
- Refresh token: opaco, 256 bits aleatórios, cookie `httpOnly; Secure; SameSite=Lax; Path=/api/v1/auth`. No banco fica só o SHA-256. Validade de 30 dias, renovada a cada rotação.
- Rotação a cada uso; reuso de token revogado revoga todos os tokens do usuário.
- `POST /refresh` e `POST /logout` exigem `Origin` igual a `FRONTEND_URL` (defesa em profundidade além do SameSite). CSRF do Spring desligado na API stateless. CORS só para `FRONTEND_URL`.
- O callback do Google nunca coloca tokens na URL: grava o cookie e redireciona.

## Consequências
- Front e API precisam estar no mesmo site.
- Duas abas renovando ao mesmo tempo contam como reuso (detalhe e mitigação no ADR 007, Etapa 1).
