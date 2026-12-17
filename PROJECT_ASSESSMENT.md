# Health Chain Sandbox — architecture and scope

Health Chain began as a 2017 blockchain hackathon idea. The [original scheduling diagram](804723256_50283.jpg) and [payment workflow](804726311_29372.jpg) trace a patient’s journey from finding a clinician to paying that clinician directly. The sandbox explores how a booking service can match a transfer to the right appointment without taking custody of funds.

## Current implementation

A single Java 21 application serves the [booking page](src/main/resources/static/index.html) and [REST API](src/main/java/com/healthchain/sandbox/ApiController.java). [BookingService](src/main/java/com/healthchain/sandbox/BookingService.java) stores three clinician profiles, four sample slots, reservations and simulated transfers in memory.

| Operation | Current behavior |
| --- | --- |
| Find a clinician | `GET /api/doctors?q=...` matches a name, specialty or city. |
| Check availability | `GET /api/slots` lists slots without a reservation. |
| Reserve a slot | `POST /api/bookings` creates an `AWAITING_PAYMENT` booking with a generated destination and a 15-minute payment deadline. |
| Record a test transfer | `POST /api/simulated-transfers` stores the supplied transfer by ID. Recording the same ID again replaces the previous entry. |
| Confirm payment | `POST /api/bookings/{bookingId}/confirm` checks the booking, deadline and transfer. A successful check marks the transaction ID as used and changes the booking to `PAID_CONFIRMED`. |
| Inspect bookings | `GET /api/bookings` returns all bookings in the current process. |

Confirmation requires a recorded, unused transaction ID, the expected `BTC_SIM` asset and destination, at least the quoted amount and at least two reported confirmations. The browser supplies these observations. The current service checks them against the booking but cannot independently establish settlement or identify the payer.

Reservation creation is synchronized within one application instance. Expired payments fail validation, but the service retains the reservation. The [implementation plan](RCS_IMPLEMENTATION_PLAN.md) covers persistent holds, automatic release and recovery across restarts.

## Proposed simulation and reconciliation engine

The engineering question is how to keep payment decisions consistent with a changing chain while preserving appointments already promised to patients. The planned Java engine can run scenarios without the web application. It receives synthetic transfers, blocks and delivery events and produces a trace of each node’s selected branch, payment evidence and reconciliation decisions. Appointment data stays in the booking application.

### Simulation rules

- A scenario defines a seed, initial balances, network topology, fault schedule and rules version. A virtual clock orders events by simulated time and then by sequence number. The runner records inputs so that the same failure can be reproduced without wall-clock timing.
- Each simulated node maintains a pool of pending transactions, a tree of blocks linked by parent ID and a ledger for its selected branch. A transfer consumes the next sequence number for its sender and debits an available balance. Conflicting transfers can appear on competing branches. Only one transfer with a given sender and sequence number can apply on a single branch.
- The simulator assigns equal weight to each valid block. Each node selects the longest valid branch it has received, breaking ties by the lowest tip ID. This simplified rule is specific to the sandbox. Nodes may disagree during a partition and must converge once they receive the same valid blocks.
- On a branch change, a node finds the common ancestor, undoes the old suffix, applies the new suffix and rechecks displaced transfers against the new balances and sequence numbers. A transfer included at height H on the selected chain has depth `tipHeight - H + 1`. A transfer absent from that chain has depth zero.
- The payment service observes one configured node. It reevaluates affected intents after each change of tip, including payments previously marked confirmed. An unavailable observation triggers a retry. Only evidence of a branch change or reduced depth can invalidate a prior confirmation in this model.

### Worked example

The first planned scenario uses the existing two-confirmation threshold. Both branches start from the same parent. The observing node receives the longer branch in one update.

| Observed chain | Evidence for transfer T | Payment | Appointment |
| --- | --- | --- | --- |
| A1 includes T | Depth 1 | Pending | Held |
| A1 → A2 | Depth 2 | Confirmed | Booked once |
| B1 → B2 → B3 replaces A1 → A2 | T absent | Reconciliation required | Still booked, flagged for follow-up |
| B4 includes T again | Depth 1 | Reconciliation required | Still booked |
| B5 extends B4 | Depth 2 | Confirmed again | Same booking, flag cleared |

If B1 instead contains a conflicting transfer that spends the same sender sequence number, T cannot return on that branch. The payment remains flagged. The engine records the reversal and its cause without deleting the earlier confirmation. A late payment for an expired hold cannot take a slot from a later booking.

### Independent verification

A separate reference model will reconstruct the observing node’s valid branches from raw scenario inputs after each event. It will recompute balances, transfer inclusion, depth and expected payment state from genesis without calling the simulator’s branch selection, rollback or payment decision code. The test runner will compare each transition, including intermediate incorrect confirmations that a final snapshot could miss.

For each mismatch, the runner will retain the seed, rules version, ordered inputs, first divergent event and expected and actual states. A second run will compare hashes of canonically ordered state and decision traces. The [validation plan](RCS_IMPLEMENTATION_PLAN.md) defines the scenario counts and acceptance checks.

## Planned workspaces

| Role | Responsibilities | Access boundary |
| --- | --- | --- |
| Patient | Compare specialties, ratings, reviews and availability. Reserve a slot and track payment. | Public profiles and the patient’s own bookings. |
| Clinician | Configure simulated receiving destinations and accepted assets. Review appointments, payment details and reconciliation history. | The clinician’s own practice and private payment settings. |
| Secretary | Publish available hours, block time, reschedule or cancel bookings and follow up on payment exceptions. | Assigned clinicians only. Payment settings remain private and settlement requires ledger evidence. |

All scenarios use synthetic identities, reviews and transactions. Clinical records, diagnoses, prescriptions, private wallet keys and transfers of real funds are outside the sandbox’s scope.

## Proposed payment architecture

The design separates the question “Which booking does this payment cover?” from “Who sent it?” A destination allocated to one payment intent links an observed transfer to a booking. A transaction ID helps locate the transfer. Neither establishes the sender’s identity.

### Payment lifecycle

1. The scheduling service places a temporary hold on an available slot. The patient selects an asset and network accepted by the clinician.
2. The payment service records a `PaymentIntent` with an immutable quote, booking reference, destination, expiry and confirmation threshold. Changes to the clinician’s settings apply to new quotes.
3. The service queries the `BlockchainGateway` output port. Its adapter translates ledger observations into a `SettlementEvidence` value containing the network, asset, transaction reference, destination, amount, observation time, confirmation depth and finality status.
4. Initial confirmation requires a successful transfer on the selected branch, sufficient depth, matching network, asset and destination, at least the quoted amount and an active hold before expiry. The transfer reference binds to one intent. Retrying an operation cannot create a second settlement.
5. Once booked, the appointment and payment have separate states. A reversal flags the existing booking. Recovery of the same transfer can clear the flag without creating another booking or applying the original hold deadline again.
6. An unpaid hold expires at its deadline and releases the slot. A late transfer enters reconciliation so it cannot displace a subsequent reservation.

### Assets and network costs

The planned catalog includes simulated native coins and stablecoins. Each asset and network pair defines its precision, confirmation policy and estimated fee. Prices use integer amounts in the asset’s smallest unit. A token identifier distinguishes assets that share a ticker on the same network.

The checkout lists supported options with estimated fees and confirmation times. A common simulated reference currency makes fees comparable across networks. The quote fixes the selected asset, network and amount. A payment in another asset or on another network requires separate reconciliation.

### Adapter contract

The planned `simulated` Spring profile selects `SimulatedBlockchainGateway`. A controlled clock and seeded scenarios make block production, receipts, delayed confirmations, rejected transfers and temporary outages reproducible. The adapter reports observations. The payment service owns the decision to confirm a booking.

An optional `evm-test` profile would select `Web3jBlockchainGateway` for a separate local EVM test node. The adapter would read transactions and receipts over JSON-RPC. Both adapters must pass the same contract tests before they can be treated as interchangeable. The offline workflow requires only the simulator.

## Planned local deployment

The simulator will run in one JVM with in-memory nodes and file-based traces. The first milestone uses the existing Java and JUnit dependencies. Later persistence work targets a local SQLite file with a prepared JDBC driver. PostgreSQL remains an option for concurrency tests where already available. The service split will follow the scheduling, payment and audit boundaries established in the single application.

A Spring API Gateway will route browser requests to locally registered services. An identity service will issue short-lived JWTs for fictional accounts. Each service will check access to its own resources and expose health, readiness, build information and metrics through Spring Boot Actuator.

The target deployment runs as local Java processes without Docker, cloud accounts or public blockchain access.
