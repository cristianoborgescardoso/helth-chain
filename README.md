# Health Chain Sandbox

Health Chain Sandbox explores a payment failure that can happen after an appointment is booked. What should happen to the reservation if a competing blockchain branch replaces the blocks that confirmed its payment?

The current Java 21 and Spring Boot prototype reserves appointments, matches simulated transfers to booking-specific destinations and prevents a second reservation for the same slot. The browser supplies the confirmation count.

## Planned system

The booking application will be the first client of a standalone payment settlement engine backed by a deterministic multi-node blockchain simulator. The central challenge is deciding whether a payment still covers an appointment when blocks change, transfers arrive out of order and a reservation expires. A [worked example](PROJECT_ASSESSMENT.md#worked-example) follows one appointment through confirmation, reversal and recovery.

The correctness target is zero differences from an independently written reference model (the oracle) over 10,000 seeds. A failure shrinker will reduce each discrepancy to a small, replayable sequence of events while retaining the original seed.

The planned release also includes patient, clinician and secretary workspaces, Spring Cloud Gateway, local service discovery, JWT authentication and Spring Boot Actuator. The [implementation plan](RCS_IMPLEMENTATION_PLAN.md) defines acceptance checks for both the engine and the integrated application.

All examples use fictional aliases and `BTC_SIM`, a test asset with no monetary value. The application runs without a wallet, a blockchain node or an external payment provider.

## Running locally

The project requires JDK 21 and Maven. The first build and launch may need access to a Maven repository to resolve dependencies and plugins. The following commands run from the directory containing [pom.xml](pom.xml).

```sh
mvn --version
mvn test
mvn spring-boot:run
```

The Maven version output should list Java 21. Spring Boot serves the [booking page](http://localhost:8080/) and the REST API on the same port.

## Booking walkthrough

1. Open the booking page in two tabs. A fresh instance lists four sample slots with fixed UTC timestamps.
2. In the first tab, keep the **Demo Patient** alias and select **Reserve** for `slot-101`. The page displays the booking ID, a simulated destination and a price of 25,000 satoshis.
3. In the second tab, try to reserve the same slot before refreshing. The service returns `SLOT_UNAVAILABLE`. **Refresh availability** removes the slot from the list.
4. In the first tab, select **Simulate valid payment and confirm** within 15 minutes. The page displays `Confirmed: PAID_CONFIRMED`.

The [booking list](http://localhost:8080/api/bookings) shows the resulting state and transaction ID. Clinician search is currently available through the API, for example [a search for Cardiology](http://localhost:8080/api/doctors?q=Cardiology).

## Current limits

- Bookings and transfers live in memory. Restarting the application restores the sample schedule and clears all reservations.
- The 15-minute deadline applies to payment confirmation. After the deadline, the service returns `PAYMENT_EXPIRED` and the slot remains reserved until restart.
- The browser supplies the simulated transfer and confirmation count. The demo has no authentication or independent ledger. It is intended for local use with synthetic data only.

[BookingServiceTest](src/test/java/com/healthchain/sandbox/BookingServiceTest.java) covers a successful payment, a second reservation for the same slot, a mismatched destination and insufficient confirmations.

## Documentation

- [Architecture and scope](PROJECT_ASSESSMENT.md) describes the current implementation and the proposed payment and scheduling boundaries.
- [Implementation plan](RCS_IMPLEMENTATION_PLAN.md) covers the first eight hours, automated validation and manual demonstrations.

## License

Health Chain Sandbox is distributed under the [MIT License](LICENSE).
