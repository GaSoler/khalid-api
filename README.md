# Khalid API

API de agendamento para barbearia (dono que também atende, barbeiros, clientes e admin). Java 25, Spring Boot 4.2, PostgreSQL 16.

> Status: **Etapa 0** (base do projeto). Autenticação, agendamento, relatórios e operação entram nas etapas seguintes.

## Requisitos
- JDK 25
- Docker (Compose e Testcontainers)

## Primeiro uso: Maven Wrapper
O repositório traz `.mvn/wrapper/maven-wrapper.properties`. Gere os scripts uma única vez (precisa de Maven instalado) e versione `mvnw`, `mvnw.cmd`:

```bash
mvn -N wrapper:wrapper -Dtype=only-script -Dmaven=3.9.11
```

## Como rodar
```bash
cp .env.example .env        # ajuste a senha
docker compose up --build   # sobe Postgres 16 e a API (perfil local)
curl http://localhost:8080/actuator/health
```

API e banco ficam ligados a 127.0.0.1. Swagger UI: http://localhost:8080/swagger-ui.html (desligado no perfil `prod`).

Para rodar a API pela IDE, suba só o banco (`docker compose up db`), exporte as variáveis do `.env` (`DB_URL=jdbc:postgresql://localhost:5432/khalid`, `DB_USER`, `DB_PASSWORD`) e use `SPRING_PROFILES_ACTIVE=local`.

## Testes
```bash
./mvnw verify
```
Roda testes unitários, ArchUnit e testes de integração com Testcontainers (Postgres real; Docker precisa estar ativo) e aplica o `jacoco:check` (70% de linhas nos pacotes `service` e `domain`).

## Configuração (variáveis de ambiente)
| Variável | Padrão | Uso |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/khalid` | JDBC |
| `DB_USER` / `DB_PASSWORD` | `khalid` / vazio | credenciais |
| `DB_POOL_SIZE` | `10` | HikariCP (não aumentar sem medir) |
| `BUSINESS_ZONE` | `America/Sao_Paulo` | fuso de negócio (só na borda) |
| `SPRING_PROFILES_ACTIVE` | nenhum | `local` ou `prod` |

Segredos só por variável de ambiente; `.env` está no `.gitignore`.

## Decisões
ADRs em [`docs/adr`](docs/adr): stack, pacotes por domínio, JdbcClient vs JPA, ProblemDetail, refresh token em cookie, decisões adiadas.

## Exigências para o deploy (VPS, fica para depois)
- A API não publica porta no host; só o Caddy a alcança pela rede do compose (porta publicada pelo Docker passa por cima do UFW).
- Pelo Caddy, só `/actuator/health` fica acessível; `/actuator/prometheus` fica na rede interna.
- Um coletor com histórico (Prometheus ou serviço gerenciado) é o que permite avaliar os gatilhos do ADR 006.
- Container com `mem_limit`, `stop_grace_period: 30s` e `ENTRYPOINT` em forma exec (já no Dockerfile).
