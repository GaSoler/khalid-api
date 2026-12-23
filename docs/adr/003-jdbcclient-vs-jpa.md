# ADR 003: JPA para escrita e CRUD, JdbcClient para leituras complexas

- Status: aceito

## Contexto
Escritas e CRUD simples se beneficiam de JPA. Relatórios (agrupamento por dia em fuso de negócio, receita, ocupação) são SQL de agregação, onde o ORM atrapalha.

## Decisão
- Escrita e CRUD: Spring Data JPA. Entidades com UUID atribuído pela aplicação usam `@Version` ou `Persistable`, para o `save()` não virar merge com SELECT antes do INSERT.
- Leituras complexas e relatórios: `JdbcClient`, em classes `*Queries` (ex.: `ReportQueries`). Nenhuma agregação de relatório via JPA.
- Schema só pelo Flyway; `ddl-auto=validate`. Migration aplicada nunca é editada.
- Violação da exclusion constraint `no_barber_overlap` (SQLSTATE 23P01) vira 409; qualquer outra violação de integridade é bug (500). A tradução fica no `@RestControllerAdvice`, porque com JPA o INSERT pode sair só no flush/commit.

## Consequências
- Duas formas de acesso a dados; a regra de ArchUnit evita que se misturem.
- SQL de relatório é testado contra Postgres real com dados de seed.
