# Health Chain Sandbox — implementation plan

The primary deliverable is a deterministic blockchain simulator and a payment reconciliation engine that can run independently of the booking application. The [existing Spring Boot prototype](README.md) will be the first client. Today it accepts a confirmation count from the browser. The planned engine will calculate that count from the blocks visible to a simulated node.

The [architecture and worked example](PROJECT_ASSESSMENT.md#worked-example) define how a previously confirmed payment can lose and regain its backing. All milestones below are planned work. The time estimates and test targets are prospective.

## 1. First eight hours — reproduce one payment reversal

The first milestone uses a single observing node, one synthetic asset, a fixed clock and a scripted fork. It changes the source of payment evidence while preserving the existing booking flow.

| Elapsed hours | Work | Observable result |
| --- | --- | --- |
| 0–1 | Extract the ledger lookup behind the `BlockchainGateway` port and capture existing behavior in tests. | The four existing JUnit cases still pass. |
| 1–3 | Model transfers, a pending pool, parent-linked blocks and an in-memory ledger. | A test can include a queued transfer in A1 and extend the branch with A2. |
| 3–5 | Select the longest valid branch, calculate depth and replace the browser-supplied count in the simulation path. | A transfer reaches depth two only when A2 is applied. |
| 5–6 | Separate booking status from payment status and connect the observer to one reservation. | The second confirmation books the appointment once. |
| 6–7 | Introduce a longer branch without the transfer and recalculate evidence from the selected branch. | The payment enters reconciliation and the appointment remains booked. |
| 7–8 | Add a repeatable JUnit scenario and a human-readable event trace. | Two runs produce identical decisions for the same scripted input. |

- **Automated validation.** Assert payment depth 1 → 2 → 0, one booking ID throughout, one reversal and no duplicate settlement when the last update is delivered twice.
- **Manual check.** Run the planned scenario test and read its trace in the terminal. The selected tip changes from A2 to B3, payment support disappears and the slot remains unavailable. A second run produces the same trace.

## 2. Multiple nodes, partitions and conflicting transfers

A seeded event queue will drive virtual time, block propagation, delayed or duplicate delivery and temporary partitions. Each node will maintain its own pending pool and ledger. Incremental rollback and reapplication will replace full recomputation in the simulation engine.

- **Automated validation.** Split three nodes into two groups. Include conflicting transfers with the same sender sequence number on opposite branches. After all blocks arrive, every node must agree on the tip, balances and winning transfer. No branch may apply both transfers.
- **Manual check.** Pause propagation, extend both branches and restore communication. Inspect the common ancestor, discarded blocks and the surviving transfer in the trace.

## 3. Reconciliation and recovery

The payment engine will distinguish a pending transfer, an unavailable node and a confirmed transfer displaced by a branch change. An append-only history will link every decision to its observed tip and intent.

- **Automated validation.** Exercise loss of depth, removal, reinclusion, conflicting transfers, stale notifications, node outages and duplicate delivery. A recovered payment clears the exception once. A conflicting payment leaves it open. A timeout alone never reverses a booking.
- **Manual check.** Replay the worked example through B5. Compare the history with a second run in which B1 contains a conflicting transaction. Only the first case recovers automatically.

## 4. Independent reference model and seeded fault tests

A separate checker will rebuild expected state from raw inputs after every event. It will use full recomputation from genesis and its own validation logic. A replay command will accept a saved scenario and stop at the first discrepancy.

| Acceptance target | Measurement |
| --- | --- |
| 10,000 distinct seeded scenarios | Report completed runs by fault type, including partitions, delayed blocks, conflicting transfers, expiry and retries. Count skipped or incomplete runs separately. |
| Zero incorrect confirmations in the suite | Compare every payment transition with the checker at the same virtual time and observer view. Also detect missed valid confirmations and missed reversals. |
| Zero duplicate settlements | No transfer reference credits two intents. Repeated delivery and recovery preserve the same booking ID. |
| Reproducible replay | Rerun each seed under the same rules version. Require identical canonical state and decision-trace hashes for every pair. |
| Checker sensitivity | Deliberately miscount depth or skip a rollback in a test fixture. The checker must identify the first wrong transition. |

- **Automated validation.** Fail the suite on any discrepancy, incomplete run or missing fault category. Save a replayable failing case with the seed, inputs, rules version and first difference.
- **Manual check.** Select a failing fixture, replay its seed twice and compare the expected and observed decisions at the reported event. The unmodified engine must pass the same case.

## 5. Block explorer and audit replay

A local browser view will show node tips, competing branches, pending transactions, receipts and payment decisions along a shared timeline. An export will support reconstruction after restart.

- **Automated validation.** Rebuild state from an exported log and compare it with the live snapshot. Detect missing, duplicated or reordered log entries. Verify that a deliberately duplicated network message remains a valid logged input.
- **Manual check.** Step through A2 and B3, inspect the displaced payment and follow its booking reference. Reload the exported run and verify that the same event explains the reversal.

## 6. Persistent reservations and expiration

SQLite will store clinicians, slots, holds, bookings and cancellations. Reserving a slot and changing availability will occur in one transaction. A prepared JDBC driver will be required for this milestone.

- **Automated validation.** Competing requests produce one active hold. Exercise expiry at the exact deadline, restart during a hold, cancellation and late payment after reassignment. A reorganization cannot free a booked slot.
- **Manual check.** Reserve a slot in two tabs, restart and observe the surviving hold. Let it expire, reserve the slot again and submit the first payment late. Only the original intent enters reconciliation.

## 7. Clinician search and profiles

The booking page will support specialty, city, minimum rating and future availability filters. Profiles will show fictional reviews and upcoming slots in chronological order.

- **Automated validation.** Playwright checks combined filters, keyboard navigation, empty results and stable ordering against a seeded catalog.
- **Manual check.** Search for Cardiology in Cuiabá, open a matching profile and reserve a slot. The reserved time disappears from the available times. A city with no matches produces an empty result.

## 8. Patient, clinician and secretary workspaces

Role-based access will restrict bookings to their owners and administrative work to assigned practices. Clinicians will manage receiving settings. Secretaries will manage schedules, reservations, appointment changes and payment exceptions.

- **Automated validation.** MockMvc tests cover allowed and denied reads and writes for all three roles across two practices. Only the owning clinician can change receiving settings. No staff action can bypass payment verification.
- **Manual check.** A secretary publishes a slot, a patient reserves it and the assigned clinician sees the appointment. The secretary can reschedule it but cannot edit the clinician’s wallet settings or open another practice’s schedule.

## 9. Native coins, stablecoins and fees

A configurable catalog will define supported networks, token identifiers, decimal precision, fee estimates and confirmation policies. Checkout will show options accepted by the selected clinician and allow comparison by estimated cost and confirmation time.

- **Automated validation.** Fixtures cover different decimal scales, matching tickers with different token identifiers, wrong networks and changes to fees after checkout. The original quote remains unchanged.
- **Manual check.** Compare a simulated native coin with a stablecoin, select the stablecoin and send the quoted amount on a different network. The booking stays pending. A valid transfer on the selected network can settle it.

## 10. Local Spring services and API Gateway

Scheduling, payment verification and audit will run as separate Java processes with service discovery. The Spring API Gateway will provide the browser entry point.

- **Automated validation.** Integration tests verify registration, routing, timeouts and recovery. A payment service outage leaves the booking unconfirmed. Retries after recovery produce one settlement.
- **Manual check.** Stop the payment service while a booking is pending. The gateway reports temporary unavailability and the schedule remains accessible. Restart the service and retry the payment.

## 11. Identity and observability

A local identity service will issue short-lived JWTs for fictional accounts. Spring Boot Actuator will expose health, readiness, build information and metrics for each service.

- **Automated validation.** API tests reject expired or altered tokens and enforce the role boundaries from milestone 8. Health checks identify an unavailable service.
- **Manual check.** Sign in under each role and compare the available actions. Let a test token expire and verify that protected actions require a new session. Check readiness before and after a service restart.

## 12. Concurrent scheduling

A load driver will send competing reservations through the gateway while holds expire, payments arrive and clients retry requests.

- **Automated validation.** At least 100 simulated clients compete for a single slot and then a mixed set of slots. The report lists accepted requests, conflicts, errors and p95 latency. No slot has overlapping active reservations or more than one confirmed booking at a time.
- **Manual check.** Run the single-slot scenario and compare the load report with the agenda and audit history. Exactly one reservation wins while the hold is active.

## 13. Offline release and end-to-end workflows

The release will include dependency preparation, local startup and reset commands, responsive workspaces and simulated cancellation and refund flows.

- **Automated validation.** With dependencies and browser binaries already available, a clean offline run starts the services, seeds the catalog and completes the Playwright journeys for all three roles.
- **Manual check.** Start from a clean copy with the prepared dependencies and networking limited to localhost. Publish a slot, book it, simulate payment, cancel, inspect the simulated refund and rebook. Reset the fixtures and verify that the original schedule returns.

## Optional extension — local EVM adapter compatibility

A shared contract suite will define the expected observations for pending, confirmed, failed and unavailable transactions. The offline suite will exercise the simulator. A separate optional integration will use Web3j and a local EVM test node.

- **Automated validation.** An architecture test checks that domain and application code have no Web3j dependencies. The same contract assertions apply to both adapters, with separate fixture setup.
- **Manual check.** Run the seeded scenarios under the `simulated` profile and inspect the normalized evidence. When the optional node is available, repeat under `evm-test` and compare the resulting booking states.

The core acceptance suite runs using the simulator alone. Web3j and an EVM node are outside the required offline environment.
