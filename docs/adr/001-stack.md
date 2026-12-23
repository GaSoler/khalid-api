# ADR 001: Stack

- Status: aceito

## Contexto
Projeto de portfólio para vagas de backend Java. A stack precisa ser a que o mercado usa hoje e defensável em entrevista.

## Decisão
Java 25 (LTS), Spring Boot 4.2, Maven com wrapper, PostgreSQL 16, Flyway, Spring Data JPA + JdbcClient, MapStruct, springdoc-openapi, Actuator/Micrometer/Prometheus, logs estruturados nativos (ECS). Testes com JUnit 6, AssertJ, MockMvc, RestTestClient, Testcontainers, ArchUnit e JaCoCo. Sem Lombok (records para DTOs, classes explícitas para entidades). Login com Google direto via OAuth2, sem SDK de terceiros.

As dependências entram na etapa em que são usadas: Spring Security (Etapa 1) e Bucket4j + Caffeine (Etapa 4). O pom não carrega código morto.

## Consequências
- Boot 4 modularizou os starters (ex.: `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`); os nomes precisam ser conferidos a cada upgrade.
- Sem Lombok: mais verbosidade nas entidades, em troca de código sem mágica de annotation processor.
- `TestRestTemplate` não é usado (deprecado no Boot 4.2); testes HTTP reais usam `RestTestClient`.
