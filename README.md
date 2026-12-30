# OrderFlow Pix

[![CI](https://github.com/Gugalzg/orderflow-pix/actions/workflows/ci.yml/badge.svg)](https://github.com/Gugalzg/orderflow-pix/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Quarkus 3.40 LTS](https://img.shields.io/badge/Quarkus-3.40%20LTS-4695EB?logo=quarkus&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3.13-FF6600?logo=rabbitmq&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)

Plataforma backend orientada a eventos para **gestão de pedidos e liquidação via Pix**, construída em arquitetura de **microsserviços** com **Java 21**, **Spring Boot 3.5**, **Quarkus 3.40 LTS**, **PostgreSQL + Flyway**, **RabbitMQ (com DLQ)**, **Docker**, **CI/CD (GitHub Actions + SonarCloud)** e **IaC para Azure (Bicep)**.

> Projeto desenhado para demonstrar práticas de produção em sistemas financeiros e de alta disponibilidade: precisão monetária (`BigDecimal`), idempotência ponta a ponta, BR Code Pix (EMVCo + CRC16-CCITT), `endToEndId` padrão BACEN, webhooks assinados com HMAC-SHA256, resiliência, mensageria assíncrona com Dead Letter Queue e observabilidade distribuída.

---

## Arquitetura

```mermaid
flowchart LR
    Client["Client / POS / Kitchen"] -->|HTTP + JWT + X-Correlation-Id| Orders["orders-service (Spring Boot 3.5 :8080)"]
    Orders --> OrdersDB[("PostgreSQL orders_db")]
    Orders -->|AFTER_COMMIT: order.created| RMQ[["RabbitMQ Exchange: orderflow.events"]]
    RMQ -->|pix.order-created.queue| Pix["pix-payment-service (Quarkus 3.40 :8081)"]
    Pix --> PayDB[("PostgreSQL payments_db")]
    PSP["Pix PSP / Webhook Simulator"] -->|POST + X-Pix-Signature HMAC-SHA256| Pix
    Pix -->|payment.confirmed / payment.failed| RMQ
    RMQ -->|orders.payment-results.queue| Orders
    RMQ -.->|Failed messages| DLQ[["Dead Letter Exchange: orderflow.dlx"]]
```

### Fluxo ponta a ponta (Pedido + Liquidação Pix)

```mermaid
sequenceDiagram
    participant C as Atendente / Cliente
    participant O as orders-service (Spring Boot)
    participant Q as RabbitMQ
    participant P as pix-payment-service (Quarkus)
    participant W as PSP / Webhook Pix

    C->>O: POST /api/v1/orders (JWT + X-Correlation-Id)
    O->>O: Calcula total em BigDecimal e persiste (PENDING_PAYMENT)
    O-->>C: 201 Created (orderId, orderCode, totalAmount)
    O->>Q: Publica order.created (AFTER_COMMIT)
    Q->>P: Consome order.created (idempotencyKey = order-{id})
    P->>P: Gera txid + BR Code EMV (CRC16-CCITT) e persiste cobrança
    W->>P: POST /api/v1/pix/webhooks/settlements (X-Pix-Signature HMAC-SHA256)
    P->>P: Valida HMAC, valor e expiração -> gera endToEndId BACEN (CONFIRMED)
    P->>Q: Publica payment.confirmed
    Q->>O: Consome payment.confirmed (idempotente)
    O->>O: Atualiza pedido PENDING_PAYMENT -> PAID (pixTxid, pixEndToEndId)
```

---

## Microsserviços

| Serviço | Stack | Porta | Responsabilidades |
|---|---|---|---|
| **`orders-service`** | Java 21, Spring Boot 3.5, Spring Security (JWT Stateless), Spring Data JPA, Flyway, Spring AMQP, Actuator/Prometheus, SpringDoc OpenAPI | `8080` | Autenticação/RBAC (`ADMIN`, `KITCHEN`, `ATTENDANT`), catálogo de produtos, ciclo de vida de pedidos com máquina de estados, emissão de `order.created` pós-commit e consumo idempotente de resultados de pagamento. |
| **`pix-payment-service`** | Java 21, Quarkus 3.40 LTS, Quarkus REST, Hibernate ORM with Panache, Flyway, SmallRye Reactive Messaging (RabbitMQ), SmallRye Fault Tolerance, SmallRye Health, Micrometer Prometheus, OpenAPI | `8081` | Geração idempotente de cobranças Pix (`Idempotency-Key`), geração de BR Code EMVCo com CRC16-CCITT, validação HMAC-SHA256 de webhooks de liquidação, mascaramento LGPD de CPF/CNPJ e publicação assíncrona de liquidação/falha. |

---

## Destaques de Engenharia

- **Precisão Financeira:** Todos os valores monetários utilizam `BigDecimal` com `RoundingMode.HALF_UP` e colunas `NUMERIC(12,2)` no PostgreSQL.
- **Padrões Pix (BACEN / EMVCo):**
  - `txid` alfanumérico dentro da faixa normativa (26–35 caracteres).
  - `endToEndId` no padrão `E{ISPB 8 dígitos}{yyyyMMddHHmm UTC}{11 alfanuméricos}` (32 caracteres).
  - Payload Pix Copia e Cola (BR Code EMVCo TLV) com checksum **CRC16-CCITT** (`0x1021` / `0xFFFF`).
- **Segurança & LGPD:**
  - Autenticação stateless via JWT (HS256) com senhas hasheadas em BCrypt e RBAC por `@PreAuthorize`.
  - Nenhum segredo hardcoded no repositório; variáveis centralizadas via `.env.example`.
  - Validação de webhooks com **HMAC-SHA256** e comparação em tempo constante (`MessageDigest.isEqual`).
  - Mascaramento automático de documentos do pagador (`***.456.789-**`) antes da persistência.
- **Alta Disponibilidade & Resiliência:**
  - Idempotência na API (`Idempotency-Key` com detecção de conflito `409`), no consumidor de eventos e no webhook.
  - Publicação de eventos somente após `AFTER_COMMIT` no banco de dados.
  - Controle de concorrência otimista (`@Version`) em pedidos e cobranças Pix.
  - Retries com backoff e encaminhamento para **Dead Letter Queues (DLQ)** (`orders.payment-results.dlq` e `pix.order-created.dlq`).
  - Tolerância a falhas com SmallRye Fault Tolerance (`@Retry`, `@Timeout`).
- **Observabilidade & Suporte a Incidentes:**
  - `X-Correlation-Id` propagado entre requisições HTTP, logs (MDC) e eventos RabbitMQ.
  - Probes de Liveness/Readiness (`/actuator/health/liveness`, `/actuator/health/readiness`, `/q/health/live`, `/q/health/ready`).
  - Métricas Prometheus (`/actuator/prometheus` e `/q/metrics`), incluindo contadores de negócio (`orderflow_pix_charges_created_total`, `orderflow_pix_settlements_confirmed_total`, `orderflow_pix_webhook_invalid_signature_total`).
  - Respostas de erro padronizadas no formato **RFC 7807 (`application/problem+json`)**.
- **Cloud Azure Ready:**
  - Infraestrutura declarativa em Bicep ([infra/azure/main.bicep](infra/azure/main.bicep)) provisionando Azure Container Apps Environment, Azure Database for PostgreSQL Flexible Server, Azure Service Bus (topics/subscriptions com DLQ) e Application Insights.
  - Profile `%azure` documentado no `pix-payment-service` para troca transparente de RabbitMQ para Azure Service Bus (AMQP 1.0).

---

## Como Executar

### 1. Subir toda a stack com Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

Serviços disponíveis após a inicialização:

| Serviço | URL |
|---|---|
| `orders-service` Swagger UI | `http://localhost:8080/swagger-ui.html` |
| `orders-service` Health / Métricas | `http://localhost:8080/actuator/health` / `/actuator/prometheus` |
| `pix-payment-service` Swagger UI | `http://localhost:8081/q/swagger-ui` |
| `pix-payment-service` Health / Métricas | `http://localhost:8081/q/health` / `/q/metrics` |
| RabbitMQ Management UI | `http://localhost:15672` (usuário/senha do `.env`) |

### 2. Executar Build, Testes Automatizados e Cobertura (JaCoCo)

Não é necessário subir Docker para executar a suíte automatizada (os testes rodam com H2 em modo de compatibilidade PostgreSQL + Flyway + In-Memory Messaging Connector):

```bash
# Linux / macOS
./mvnw clean verify

# Windows (PowerShell)
.\mvnw.cmd clean verify
```

Relatórios de cobertura JaCoCo gerados em:
- `orders-service/target/site/jacoco/index.html`
- `pix-payment-service/target/jacoco-report/index.html`

---

## Principais Endpoints

### `orders-service` (`:8080`)
- `POST /api/v1/auth/register` — Cadastra usuário (`ADMIN`, `KITCHEN`, `ATTENDANT`) e retorna JWT
- `POST /api/v1/auth/login` — Autentica e retorna JWT Bearer
- `GET/POST/PUT/DELETE /api/v1/products` — Gestão de catálogo (paginado e filtrável por `active`)
- `GET /api/v1/orders?status=PAID&userId=1` — Listagem paginada e filtrada de pedidos
- `POST /api/v1/orders` — Cria pedido (`PENDING_PAYMENT`) e dispara evento `order.created`
- `PATCH /api/v1/orders/{id}/status` — Avança máquina de estados (`PAID -> PREPARING -> READY -> DELIVERED`)

### `pix-payment-service` (`:8081`)
- `POST /api/v1/pix/charges` — Cria cobrança Pix de forma idempotente (requer header `Idempotency-Key`)
- `GET /api/v1/pix/charges/{txid}` — Consulta cobrança Pix e payload BR Code
- `GET /api/v1/pix/charges/order/{orderId}` — Consulta cobrança Pix vinculada ao pedido
- `POST /api/v1/pix/webhooks/settlements` — Recebe confirmação/falha de liquidação Pix (requer header `X-Pix-Signature: sha256=<hmac>`)

---

## CI/CD e Qualidade (SonarCloud)

O pipeline em [.github/workflows/ci.yml](.github/workflows/ci.yml) executa automaticamente a cada push/PR:
1. Build Maven multi-módulo com Java 21 (`./mvnw -B clean verify`)
2. Testes unitários e de integração dos dois microsserviços + relatórios JaCoCo
3. Análise de qualidade estática no **SonarCloud** (ativada automaticamente ao configurar o secret `SONAR_TOKEN` no GitHub)
4. Validação de build das imagens Docker multi-stage de ambos os serviços

---

## Estrutura do Repositório

```text
orderflow-pix/
├── .github/workflows/ci.yml        # Pipeline CI/CD (Maven, Testes, JaCoCo, SonarCloud, Docker)
├── infra/
│   ├── azure/main.bicep            # IaC Azure (Container Apps, Postgres Flexible, Service Bus, App Insights)
│   └── postgres/init-databases.sql # Criação dos bancos isolados (orders_db, payments_db)
├── orders-service/                 # Microsserviço Spring Boot 3.5 (Pedidos, Auth JWT, Catálogo)
├── pix-payment-service/            # Microsserviço Quarkus 3.40 LTS (Cobranças Pix, BR Code, Webhooks HMAC)
├── docker-compose.yml              # Orquestração local completa (Postgres, RabbitMQ, 2 microsserviços)
├── sonar-project.properties        # Configuração multi-módulo para SonarQube / SonarCloud
├── .env.example                    # Modelo de variáveis de ambiente (zero credenciais commitadas)
└── pom.xml                         # Maven aggregator multi-módulo
```
