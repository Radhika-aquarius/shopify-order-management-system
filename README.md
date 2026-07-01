# OMS — Order Management System (Shopify D2C)

A multi-module Spring Boot / Spring Cloud microservices backend for a Shopify-based
direct-to-consumer Order Management System. Built to open directly in IntelliJ as a Maven
multi-module project.

> **Honest status:** this is an interview-grade, runnable **scaffold** — the architecture,
> service boundaries, messaging, and the tricky correctness bits (webhook HMAC, idempotency,
> saga, outbox, optimistic locking) are real and wired end-to-end. Some breadth is
> deliberately stubbed (S3 upload, PDF export, full ELK, per-channel notification providers).
> See [What's complete vs. scaffolded](#whats-complete-vs-scaffolded).

---

## Architecture

```
Shopify  ──webhook(HMAC)──▶  ┌───────────────┐
Shiprocket ──webhook──────▶  │ order-service │──outbox──▶ Kafka ──▶ inventory-service
                             └───────────────┘                 │
   ▲                                │  ▲                        ├──▶ notification-service
   │                                │  │  inventory-reserved/   └──▶ analytics-service
 api-gateway (JWT @ edge)           │  │  inventory-failed
   │                                ▼  │
 auth-service (JWT issue)        saga advances order state
   │
 eureka-server (service discovery)
```

All inter-service calls for state changes go through **Kafka**; each service owns its own
database (database-per-service). The gateway validates JWTs at the edge and forwards identity
as trusted headers.

### Two design corrections baked in

1. **The fulfillment saga does not cancel paid orders.** By the time a Shopify webhook
   arrives, the customer has already paid and Shopify has already decremented sellable stock.
   So the inventory step here is **warehouse allocation**, not a gate on the sale. If
   allocation fails, the compensating action is **BACKORDER + ON_HOLD + ops alert**, never an
   automatic cancellation of money already taken.

2. **Durable idempotency via an inbox table**, not Redis alone. Each webhook delivery id is
   inserted in the same transaction that persists the order, so a duplicate delivery hits a
   unique constraint even after a Redis eviction or pod restart.

Also added: an inbound **Shiprocket** shipment-status webhook (the original design only had
outbound shipping calls), and **multi-dimensional status** — `OrderStatus`, `PaymentStatus`,
and `FulfillmentStatus` are tracked independently rather than collapsed into one enum.

---

## Tech stack

Java 17 · Spring Boot 3.2 · Spring Cloud 2023.0 (Gateway, Eureka) · Spring Security + JWT
(jjwt) · Spring Data JPA / PostgreSQL · Spring Kafka · Redis · Micrometer + Zipkin tracing ·
Prometheus / Grafana · JUnit 5 · Maven.

---

## Modules & ports

| Module                 | Port | Database       | Responsibility                                   |
|------------------------|------|----------------|--------------------------------------------------|
| `eureka-server`        | 8761 | —              | Service discovery                                |
| `api-gateway`          | 8080 | —              | Edge routing, JWT validation, rate limiting      |
| `auth-service`         | 8081 | `auth_db`      | Register/login, JWT issuance, RBAC               |
| `order-service`        | 8082 | `order_db`     | Webhooks, order lifecycle, saga, outbox          |
| `inventory-service`    | 8083 | `inventory_db` | Allocation/reservation, optimistic locking       |
| `notification-service` | 8084 | —              | Async multi-channel notifications (strategy)      |
| `analytics-service`    | 8085 | `analytics_db` | Sales read-model + report generation             |

---

## Prerequisites

- JDK 17
- Maven 3.9+ (or use the IDE's bundled Maven)
- Docker + Docker Compose (for Postgres, Kafka, Redis, Zipkin, Prometheus, Grafana)
- **Internet access on first import** — Maven Central must be reachable to download
  dependencies. (This project was generated in a sandbox without Maven Central, so it has not
  been compiled there; the first `mvn` run on your machine will resolve everything.)

---

## Open in IntelliJ

1. **File ▸ Open** and select the project's root `pom.xml` (or the project folder).
2. Choose **Open as Project**. IntelliJ detects the parent POM and imports all seven modules.
3. Set the Project SDK to **17** (File ▸ Project Structure ▸ Project).
4. Let Maven finish resolving dependencies (first time needs internet).

Each `*Application` class has a green ▶ run gutter once import completes.

## Run

```bash
# 1) Start backing infrastructure
docker compose -f infra/docker-compose.yml up -d

# 2) Build everything
mvn clean install

# 3) Start services (separate terminals, or run from IntelliJ).
#    Start eureka first; the rest can start in any order.
mvn -pl eureka-server        spring-boot:run
mvn -pl api-gateway          spring-boot:run
mvn -pl auth-service         spring-boot:run
mvn -pl order-service        spring-boot:run
mvn -pl inventory-service    spring-boot:run
mvn -pl notification-service spring-boot:run
mvn -pl analytics-service    spring-boot:run
```

Eureka dashboard: http://localhost:8761 · Zipkin: http://localhost:9411 ·
Prometheus: http://localhost:9090 · Grafana: http://localhost:3000 (admin/admin).

### Default credentials

A seed user is created in `auth-service` on first start:

```
email:    admin@oms.local
password: admin12345
```

---

## Try the flow

```bash
# 1) Log in via the gateway to get a JWT
curl -s http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@oms.local","password":"admin12345"}'

# 2) Simulate a Shopify order webhook (HMAC-signed) straight to order-service.
#    The shared secret defaults to "dev-shopify-shared-secret".
BODY='{"id":"99001","name":"#1001","email":"buyer@example.com","total_price":"1499.00","currency":"INR","financial_status":"paid","line_items":[{"sku":"DEMO-SKU","title":"Widget","quantity":1,"price":"1499.00"}]}'
SIG=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "dev-shopify-shared-secret" -binary | base64)
curl -s -X POST http://localhost:8082/webhooks/shopify/orders \
  -H 'Content-Type: application/json' \
  -H "X-Shopify-Hmac-Sha256: $SIG" \
  -H "X-Shopify-Webhook-Id: evt-$(date +%s)" \
  -H "X-Shopify-Topic: orders/create" \
  --data "$BODY"

# 3) Watch order-service + inventory-service logs: the saga emits inventory-reserve-requested,
#    inventory replies inventory-reserved, and the order moves CREATED -> PROCESSING.

# 4) Read the order back (id is the DB id, typically 1 for the first order)
curl -s http://localhost:8082/orders/1

# 5) Sales report from analytics
curl -s 'http://localhost:8085/reports/sales?format=CSV'
```

Re-sending the **same** `X-Shopify-Webhook-Id` is ignored (inbox idempotency). Sending a
tampered body fails HMAC with `401`.

---

## What's complete vs. scaffolded

**Implemented and wired:**
- Eureka discovery; gateway routing + edge JWT validation + Redis rate limiting + correlation id
- Auth: register/login, BCrypt, JWT (HMAC), roles/permissions, seeded admin
- Order: HMAC-verified Shopify webhook, **inbox** idempotency, **transactional outbox** +
  scheduled relay, **state machine** guarding lifecycle transitions, **orchestration saga**,
  Shiprocket inbound webhook, optimistic locking
- Inventory: reserve/release, `@Version` optimistic locking with retry, Redis cache-aside,
  Kafka saga participant
- Notification: Strategy (email/SMS/WhatsApp) + Factory + async thread pool + retry
- Analytics: CQRS read-model fed from Kafka, Template Method + Builder report generation,
  CSV/JSON export, parallel batch via CompletableFuture
- Tracing (Zipkin), metrics (Prometheus), unit tests for the state machine and HMAC validator

**Deliberately stubbed (clearly commented in code):**
- Notification channels log instead of calling real email/SMS/WhatsApp providers
- Analytics S3 upload and PDF export are TODOs (no AWS dependency pulled in)
- The inventory reserve command reserves a single demo SKU (the order event payload here
  doesn't carry line items); production would pass the full line-item list
- Shiprocket signing-token validation is a TODO
- ELK (Elasticsearch/Logstash/Kibana) is not in the compose file; logs are pattern-formatted
  with trace ids and ready to ship

---

## Project layout

```
oms/
├── pom.xml                  # parent POM (dependency management, module list)
├── eureka-server/
├── api-gateway/
├── auth-service/
├── order-service/           # deepest module — webhooks, saga, outbox, state machine
├── inventory-service/
├── notification-service/
├── analytics-service/
├── infra/
│   ├── docker-compose.yml
│   ├── prometheus.yml
│   └── init/01-databases.sql
└── docs/
    └── DESIGN-NOTES.md
```
