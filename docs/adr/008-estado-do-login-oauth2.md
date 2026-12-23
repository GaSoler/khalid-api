# ADR 008: Sessão HTTP restrita à cadeia do login OAuth2

- Status: aceito

## Contexto
O authorization code flow do Spring guarda o `state` e o `nonce` entre a ida ao Google e o callback. Por padrão isso fica na sessão HTTP, mas a API é stateless.

## Decisão
Duas `SecurityFilterChain`:

1. `/api/v1/auth/oauth2/**` (autorização e callback): sessão `IF_REQUIRED`, só para guardar o estado do fluxo. O handler de sucesso (e o de falha) invalida a sessão e limpa o contexto de segurança; nenhuma sessão sobrevive ao login.
2. Todo o resto: `STATELESS`, autenticação por JWT Bearer, CSRF desligado.

Alternativa descartada: repositório de authorization request em cookie assinado. Evita a sessão, mas é código de segurança customizado para manter, sem ganho prático com uma instância só.

## Consequências
- Com mais de uma instância da API, o callback precisa cair na mesma instância que iniciou o fluxo (sticky session) ou o estado precisa ir para um repositório compartilhado. Hoje é uma instância (ver ADR 006).
- O cookie `JSESSIONID` existe só durante o login e é invalidado no fim.
