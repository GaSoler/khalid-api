# ADR 006: Decisões adiadas (mensageria, Redis, Kubernetes, janela de tolerância do refresh)

- Status: aceito (nada disto é implementado agora)

## Contexto
Cada tecnologia abaixo resolve um problema que o projeto ainda não tem. Adotar antes da hora é custo sem evidência.

## Decisão
Só implementar quando o gatilho mensurável acontecer, registrando em novo ADR o que foi medido.

| Tema | Gatilho | Antes disso |
|---|---|---|
| Mensageria (RabbitMQ/Kafka) | Notificações externas (WhatsApp, e-mail, Google Calendar) que não podem atrasar a requisição, ou mais de um consumidor para o mesmo evento | Transactional outbox (tabela `outbox` + `@Scheduled`) |
| Redis | p95 de `GET /customer/barbers/{id}/available-times` acima de 300 ms com dados reais, ou rate limit compartilhado entre mais de uma instância | Cache local (Caffeine) |
| Kubernetes | Necessidade real de mais de um nó ou escala horizontal da API, ou vários ambientes com deploy rolling que o Compose não atenda | Docker Compose em uma VPS (escolha correta para este porte) |
| Janela de tolerância no refresh | `auth.refresh.reuse.detected` subindo sem sinal de ataque (abas simultâneas, respostas perdidas) | Reuso revoga tudo |

Métricas: `http.server.requests` (com histograma de percentis habilitado), `hikaricp.connections.pending`, `auth.refresh.reuse.detected`, memória da JVM. Os gatilhos são avaliados no histórico do coletor que entra com o deploy, não no `/actuator/metrics` (que só mostra o instante).

## Consequências
- Menos infraestrutura para operar e explicar.
- Se o gatilho disparar, a migração é planejada com medição, não por suposição.
