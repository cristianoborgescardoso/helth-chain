# Health Chain Sandbox — RCS implementation plan

## Project statement for Meridian

Health Chain Sandbox is a local-first, Java 21/Spring Boot fictional appointment marketplace. A person searches synthetic clinician profiles, selects a slot, reserves it, and completes a deterministic simulated cryptocurrency payment. The hard engineering problems are conflict-free scheduling, non-custodial payment-intent verification, and an auditable event stream whose state can be replayed. It is based on my 2017 project idea and the diagrams retained in this repository.

It deliberately excludes clinical records, diagnoses, real people, private keys, real wallet addresses, and real payment networks.

## Current functional starting point

The current app supports seeded fictional availability, a 15-minute booking hold, one booking per slot, a unique simulated receiving address per booking, payment validation, and an in-browser happy-path demo. The `node:test` suite exercises essential business rules.

Run it:

```powershell
cd projects\helth-chain
$env:JAVA_HOME='D:\windows_apps\jdk-21.0.7'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn test
mvn spring-boot:run
```

Then open `http://localhost:8080`.

## Task plan

Every task is intended to be a substantial, tested milestone rather than a short UI tweak. Complete and review each before the next.

| Task | Build outcome | Agent validation | Your manual validation |
| --- | --- | --- | --- |
| 1. Booking domain and availability | Persist clinicians, slots, holds, cancellations and bookings in SQLite; slot conflict handling remains correct after restart. | Unit/integration tests create competing holds, expire clocks and restart the app; invariant report shows no overlapping confirmed booking. | Open two browser tabs; attempt to reserve the same slot. Confirm the second attempt is refused, then restart and see the first reservation remains. |
| 2. Search and clinician discovery | Search/filter by specialty, city, rating and future availability; profile page explains the fictional review model. | Playwright scenarios assert filters and accessible results; generated fixtures check sort order deterministically. | Search `Cardiology`, change the city filter, and inspect that only matching synthetic profiles and slots are displayed. |
| 3. Payment-intent engine | Address allocator interface, expiry jobs, transaction state machine, idempotency keys and local deterministic ledger. | Tests cover wrong asset/address/value, duplicate transaction, expiry, re-submission, confirmation progression and replay. | Make one valid simulated payment; then use developer/API helper to submit a transaction with insufficient amount or wrong recipient and verify the booking is not confirmed. |
| 4. Event-sourced audit and reconciliation | Append-only event log, booking projection, payment reconciliation page and deterministic replay command. | Replay each generated event fixture into a fresh database and compare projections byte-for-byte; intentionally corrupt fixtures and expect rejection. | Create several bookings, visit the audit page, export/replay the log and compare statuses with the live view. |
| 5. Concurrent scheduling hardening | Transactional slot allocation, configurable hold timeout, background expiry and concurrency test driver. | 100+ concurrent simulated clients attempt the same and different slots; report proves zero duplicate confirmations and bounded latency. | Start the load scenario, watch the live capacity/audit counters, and try a reservation while it runs. |
| 6. Offline-first product workflow | Package locked dependencies, seed/reset command, responsive user journey, clinician availability editor and cancellation/refund simulation. | Fresh-machine script installs from the available mirror, seeds data, starts app and completes Playwright journeys without network. | Follow the setup guide from a clean project copy, seed fixtures, book/cancel/rebook through the browser. |

## Definition of done for the project

- A local browser user can find a fictional clinician, reserve an available slot and complete a simulated BTC payment.
- A booking is never confirmed unless the independent ledger adapter accepts the intended address, amount, asset and confirmation threshold.
- One time slot never has two confirmed bookings, including under concurrency and after restart.
- The audit log can reconstruct state exactly; automated test, Playwright and concurrency reports are visible locally.
- A reviewer can execute the documented commands offline and personally observe the workflow in a browser.

## Suggested submission framing

Classify it as **web/full-stack**. Emphasize that it is an existing personal idea with a newly functional starter repository, then describe the upcoming hard problems and measurable bars above. Do not claim real blockchain integration, real healthcare use, or custody of funds.
