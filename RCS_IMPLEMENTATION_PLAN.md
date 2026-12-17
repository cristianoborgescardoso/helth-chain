# Health Chain Sandbox — implementation plan

The [current prototype](README.md) supports in-memory reservations and simulated payments in a single Spring Boot process. The milestones below describe planned work. Each includes an automated acceptance test and a manual scenario with an observable result.

The [architecture document](PROJECT_ASSESSMENT.md) defines the role boundaries, payment contract and local deployment model. All core milestones use synthetic data and the local simulator. The optional EVM integration has a separate acceptance check.

## 1. Persistent reservations and expiration

SQLite will store clinicians, slots, holds, bookings and cancellations. Reserving a slot and updating its availability will occur in one transaction. Expiration and cancellation will release the slot.

- **Automated validation.** Two competing requests for one slot produce one active hold. Clock-controlled tests cover expiry, cancellation and payment at the deadline. Restart tests preserve confirmed bookings and release overdue holds.
- **Manual check.** Reserve the same slot from two tabs. Only the first request succeeds. Restart during the hold and verify that the slot stays unavailable until expiry, then becomes available again.

## 2. Clinician search and profiles

The booking page will support specialty, city, minimum rating and future availability filters. Profiles will show fictional reviews and upcoming slots in chronological order.

- **Automated validation.** Playwright checks combined filters, keyboard navigation, empty results and stable ordering against a seeded catalog.
- **Manual check.** Search for Cardiology in Cuiabá, open a matching profile and reserve a slot. The reserved time disappears from the available times. A city with no matches produces an empty result.

## 3. Patient, clinician and secretary workspaces

Role-based access will restrict bookings to their owners and administrative work to assigned practices. Clinicians will manage receiving settings. Secretaries will manage schedules, reservations, appointment changes and payment exceptions.

- **Automated validation.** MockMvc tests cover allowed and denied reads and writes for all three roles across two practices. Only the owning clinician can change receiving settings. No staff action can bypass payment verification.
- **Manual check.** A secretary publishes a slot, a patient reserves it and the assigned clinician sees the appointment. The secretary can reschedule it but cannot edit the clinician’s wallet settings or open another practice’s schedule.

## 4. Payment verification and ledger simulation

The payment service will query a `BlockchainGateway` port for `SettlementEvidence`. The default `SimulatedBlockchainGateway` will generate blocks, transactions and receipts under a controlled clock. Confirmation depth will come from the simulated chain.

- **Automated validation.** Tests cover missing transactions, wrong destinations, insufficient amounts, rejected receipts, delayed blocks, outages, duplicate submissions and late payments. Replaying the same scenario produces the same result.
- **Manual check.** For a two-confirmation quote, include a transfer in one block and observe a pending booking. Add the next block and verify a single confirmation of the booking. Reusing the transfer for another booking fails.

## 4A. Native coins, stablecoins and fees

A configurable catalog will define supported networks, token identifiers, decimal precision, fee estimates and confirmation policies. Checkout will show options accepted by the selected clinician and allow comparison by estimated cost and confirmation time.

- **Automated validation.** Fixtures cover different decimal scales, matching tickers with different token identifiers, wrong networks and changes to fees after checkout. The original quote remains unchanged.
- **Manual check.** Compare a simulated native coin with a stablecoin, select the stablecoin and send the quoted amount on a different network. The booking stays pending. A valid transfer on the selected network can settle it.

## 5. Adapter compatibility

A shared contract suite will define the expected observations for pending, confirmed, failed and unavailable transactions. The offline suite will exercise the simulator. A separate optional integration will use Web3j and a local EVM test node.

- **Automated validation.** An architecture test checks that domain and application code have no Web3j dependencies. The same contract assertions apply to both adapters, with separate fixture setup.
- **Manual check.** Run the seeded scenarios under the `simulated` profile and inspect the normalized evidence. When the optional node is available, repeat under `evm-test` and compare the resulting booking states.

## 6. Audit history and reconciliation

An append-only event log will record booking changes and payment decisions. A reconciliation view will surface late transfers, mismatches and unresolved payments.

- **Automated validation.** Rebuilding from the event log yields the same booking and payment states as the live application. Tests detect missing, duplicated and out-of-order events.
- **Manual check.** Let a hold expire, reserve the slot again and submit a late transfer for the first booking. The exception appears in reconciliation and the second reservation remains intact after replay.

## 7. Local Spring services and API Gateway

Scheduling, payment verification and audit will run as separate Java processes with service discovery. The Spring API Gateway will provide the browser entry point.

- **Automated validation.** Integration tests verify registration, routing, timeouts and recovery. A payment service outage leaves the booking unconfirmed. Retries after recovery produce one settlement.
- **Manual check.** Stop the payment service while a booking is pending. The gateway reports temporary unavailability and the schedule remains accessible. Restart the service and retry the payment.

## 8. Identity and observability

A local identity service will issue short-lived JWTs for fictional accounts. Spring Boot Actuator will expose health, readiness, build information and metrics for each service.

- **Automated validation.** API tests reject expired or altered tokens and enforce the role boundaries from milestone 3. Health checks identify an unavailable service.
- **Manual check.** Sign in under each role and compare the available actions. Let a test token expire and verify that protected actions require a new session. Check readiness before and after a service restart.

## 9. Concurrent scheduling

A load driver will send competing reservations through the gateway while holds expire, payments arrive and clients retry requests.

- **Automated validation.** At least 100 simulated clients compete for a single slot and then a mixed set of slots. The report lists accepted requests, conflicts, errors and p95 latency. No slot has overlapping active reservations or more than one confirmed booking at a time.
- **Manual check.** Run the single-slot scenario and compare the load report with the agenda and audit history. Exactly one reservation wins while the hold is active.

## 10. Offline release and end-to-end workflows

The release will include dependency preparation, local startup and reset commands, responsive workspaces and simulated cancellation and refund flows.

- **Automated validation.** With dependencies and browser binaries already available, a clean offline run starts the services, seeds the catalog and completes the Playwright journeys for all three roles.
- **Manual check.** Start from a clean copy with the prepared dependencies and networking limited to localhost. Publish a slot, book it, simulate payment, cancel, inspect the simulated refund and rebook. Reset the fixtures and verify that the original schedule returns.
