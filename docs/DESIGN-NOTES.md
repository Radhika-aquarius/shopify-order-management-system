# Design notes

Concise record of the non-obvious decisions, especially the corrections made to the original
design.

## 1. The saga allocates fulfillment; it does not gate the sale

Shopify owns checkout, payment capture, and sellable-stock decrement. By the time the OMS
sees an `orders/create` (or `orders/paid`) webhook, the customer has **already paid** and the
storefront's inventory has **already moved**. Treating the OMS inventory service as a
"reserve-or-cancel" gate is therefore wrong — cancelling on a reservation miss would cancel an
order the customer already paid for.

So the model here is:

- `FulfillmentStatus` = warehouse allocation against the OMS's own replica of stock.
- Allocation success → `ALLOCATED`, order `CREATED → PROCESSING`.
- Allocation failure → `BACKORDER` + order `ON_HOLD` + an ops alert (notification). A human
  decides restock vs. refund. No automatic cancellation.

`order-cancelled` (a genuine cancel, e.g. from Shopify or ops) still releases any reservation.

## 2. Idempotency: inbox table, not Redis alone

Webhooks are at-least-once. A Redis-only dedupe key can be evicted or lost on restart. The
**inbox pattern** inserts `(source, event_id)` with a unique constraint in the same
transaction that persists the order. A duplicate delivery hits the constraint and is rejected
durably. There is also a second guard on the Shopify order id, so the same order re-delivered
under a new webhook id updates rather than duplicates.

## 3. Transactional outbox

State changes and the intent to publish are written in one DB transaction (`outbox_events`).
A scheduled relay publishes PENDING rows to Kafka and marks them SENT, with attempt counting
and a FAILED terminal state. This gives at-least-once publication without a 2PC between the DB
and the broker. Consumers must be idempotent (they are).

## 4. Multi-dimensional status

A single status enum can't express "paid but unfulfilled" or "delivered then partially
refunded". The order tracks three independent dimensions:

- `OrderStatus`: CREATED, PROCESSING, PARTIALLY_SHIPPED, SHIPPED, DELIVERED, ON_HOLD,
  CANCELLED, RTO
- `PaymentStatus`: PENDING, PAID, PARTIALLY_REFUNDED, REFUNDED, FAILED (sourced from Shopify
  `financial_status`)
- `FulfillmentStatus`: UNFULFILLED, ALLOCATED, BACKORDER, PARTIALLY_FULFILLED, FULFILLED

Only the lifecycle dimension is guarded by the state machine; payment is mirrored from Shopify.

## 5. Shiprocket inbound webhook

Shipping isn't fire-and-forget. `POST /webhooks/shiprocket/status` ingests shipment-status
callbacks (picked up / in transit / delivered / RTO) and drives `SHIPPED`, `DELIVERED`, `RTO`
transitions, reusing the same inbox idempotency. Signing-token validation is marked TODO.

## 6. Concurrency

`Order` and `Inventory` carry `@Version` optimistic locks. The inventory reserve path is
`@Retryable` on `OptimisticLockingFailureException`, so two concurrent reservations on the same
SKU can't oversell — the loser re-reads and re-applies.

## 7. Security boundary

The gateway is the only ingress and validates the JWT there, forwarding `X-Auth-User` /
`X-Auth-Roles`. Downstream services trust those headers *because* the gateway is the sole
entry point. In production, inbound `X-Auth-*` headers from the internet must be stripped at
the edge before the gateway sets them.
