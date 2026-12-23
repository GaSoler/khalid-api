# ADR 004: Erros com ProblemDetail (RFC 9457) e envelope de sucesso

- Status: aceito

## Contexto
O front precisa de um formato de erro estável e legível por máquina.

## Decisão
Erros em `application/problem+json` com a propriedade extra `code` (VALIDATION_ERROR, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, CONFLICT, BUSINESS_RULE_VIOLATION, IDEMPOTENCY_KEY_REUSED, TOO_MANY_REQUESTS). Hierarquia própria de exceções de domínio (`BusinessException` abstrata) tratada num único `@RestControllerAdvice` que estende `ResponseEntityExceptionHandler`.

401 e 403 nascem no filtro de segurança e não passam pelo advice: `AuthenticationEntryPoint` e `AccessDeniedHandler` próprios montam o mesmo `ProblemDetail`. Nenhum `@ExceptionHandler` genérico captura `AccessDeniedException` (o 403 do `@PreAuthorize` viraria 500).

Sucesso: `{"data": ..., "errors": []}`; paginação 1-based na API, `limit` máximo 100. Datas ISO-8601 com offset; preços em centavos.

## Consequências
- Um único formato de erro, inclusive para segurança e rate limit (429).
- O envelope de sucesso é convenção da API, não do framework: precisa de teste de contrato.
