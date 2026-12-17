# Health Chain — project assessment and initial plan

## Origin and scope

Health Chain is a 2017 personal project idea: a marketplace for finding and booking medical appointments, comparing profiles and recommendations, and paying a booked appointment in cryptocurrency. The original BPMN diagrams show the flow from searching by region, selecting a physician and slot, sending a payment, validating it, and confirming the appointment.

The historical diagrams are useful product evidence, but they are not a functioning codebase. The current repository must gain a demonstrably functional local application before it can satisfy the RCS V2 starting-repository requirement.

## Eligibility assessment

The project is a strong candidate **if reframed as a local, fictional appointment marketplace and payment-verification simulator**:

- It is a personal idea with a clear history and motivation.
- It is an everyday health application, which the guidelines expressly permit.
- It has enough depth: search/ranking, availability and conflict-free scheduling, booking state machine, payment-intent design, confirmation/reconciliation, audit history, and end-to-end tests.
- It must not use real patients, doctors, reviews, wallet keys, transactions, accounts, or production blockchain services. Fixtures must be invented and payments must be testnet or deterministic local simulation only.

It would be ineligible if presented as handling real health/financial data or live cryptocurrency payments. It also risks rejection if submitted now because this repository contains diagrams only.

## Recommended product boundary

Build a local web app called **Health Chain Sandbox**. It demonstrates booking and non-custodial payment verification without storing private keys or moving funds. It contains fictional clinician profiles, synthetic availability, synthetic ratings, and a pluggable ledger adapter:

- `simulated-ledger` is the default and is fully deterministic/offline.
- `testnet-adapter` is optional future work, never used in RCS sessions unless allowed by the environment and program.
- No diagnosis, clinical records, prescriptions, or real identities.

## Payment verification design

The original idea of asking for the customer’s wallet address plus a receipt is not sufficient proof on its own. A transaction hash can prove that an on-chain payment reached an address for an amount, but normally cannot reliably prove which human initiated it; Bitcoin transactions may use many inputs and change addresses.

Use a **payment intent** per booking instead:

1. Create an immutable booking with a quoted amount, asset, expiry, and a unique payment reference.
2. Assign a unique receiving address to that intent. For Bitcoin, this can be derived from a physician-provided extended public key (xpub) without the platform holding private keys; alternatively, the clinician supplies a fresh address.
3. Present a BIP-21 payment URI containing that address, exact amount, and reference label.
4. The customer broadcasts the transfer with any wallet and submits the transaction ID only as a convenience.
5. The ledger adapter independently verifies recipient address, amount, asset/network, transaction existence, and a configured confirmation count. It records immutable evidence and moves the booking from `AWAITING_PAYMENT` to `PAID_CONFIRMED`.
6. Reject a transaction ID already linked to another payment intent. Expired intents are not reusable.

This removes the need to trust a screenshot/receipt and does not custody user funds. The unique receiving address is the critical anti-replay and attribution mechanism. A unique exact amount can be a fallback when only one static address is available, but it is weaker and awkward; it should not be the primary design.

## Milestones and demonstrable bars

1. **Functional starting point:** local app with seeded fictional physician search, profiles, availability, and a booking state machine. Playwright covers a complete booking flow.
2. **Scheduling correctness:** slot holds, expiry and double-booking prevention; property/integration tests demonstrate that concurrent booking attempts never confirm the same slot twice.
3. **Payment-intent engine:** unique intent/address allocation through a deterministic offline ledger; tests cover wrong recipient, insufficient amount, duplicate transaction, expiry, and confirmations.
4. **Reconciliation and audit:** administrator view of every booking/payment transition plus deterministic replay from events. A test suite validates invariants and replay results.
5. **Product polish and scale:** ranking/filtering, clinician availability editor, cancellation/refund *simulation*, and a load/concurrency harness using synthetic data.

## Success criteria

- A local browser demo lets a fictional user find a clinician, reserve a fictional slot, complete a simulated crypto transfer, and receive a confirmation.
- No two confirmed bookings share a slot.
- Payment state changes only after independent simulated-ledger verification; duplicate or wrong transfers never confirm a booking.
- Event-log replay reproduces booking/payment state exactly, and automated end-to-end and concurrency tests pass.

## Stack suited to the offline desktop

Use Java 21 and Spring Boot for the backend and serve a local web UI from the same application. Use SQLite for the initial single-machine version, with JUnit/MockMvc and Playwright for tests. Keep Maven dependencies conservative and pre-resolve them before upload; PostgreSQL can be introduced later only if concurrency/load milestones need it.
