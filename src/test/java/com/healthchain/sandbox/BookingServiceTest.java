package com.healthchain.sandbox;

import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {
    private BookingService service() { return new BookingService(Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC)); }
    @Test void confirmsOnlyMatchingValidTransfer() { var service = service(); var booking = service.createBooking("slot-101", "Ari"); service.recordTransfer(new BookingService.Transfer("tx-1", booking.payment().receivingAddress(), 25000, 2, "BTC_SIM")); assertEquals("PAID_CONFIRMED", service.confirmPayment(booking.id(), "tx-1").state()); }
    @Test void refusesDoubleReservation() { var service = service(); service.createBooking("slot-101", "Ari"); assertThrows(BookingService.DomainException.class, () -> service.createBooking("slot-101", "Bea")); }
    @Test void refusesTransferForAnotherPaymentIntent() { var service = service(); var first = service.createBooking("slot-101", "Ari"); var second = service.createBooking("slot-102", "Bea"); service.recordTransfer(new BookingService.Transfer("tx-wrong", second.payment().receivingAddress(), 25000, 3, "BTC_SIM")); assertEquals("WRONG_RECIPIENT", assertThrows(BookingService.DomainException.class, () -> service.confirmPayment(first.id(), "tx-wrong")).getMessage()); }
    @Test void requiresEnoughConfirmations() { var service = service(); var booking = service.createBooking("slot-101", "Ari"); service.recordTransfer(new BookingService.Transfer("tx-pending", booking.payment().receivingAddress(), 25000, 1, "BTC_SIM")); assertEquals("INSUFFICIENT_CONFIRMATIONS", assertThrows(BookingService.DomainException.class, () -> service.confirmPayment(booking.id(), "tx-pending")).getMessage()); }
}
