package com.healthchain.sandbox;

import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
public class BookingService {
    private static final long HOLD_MILLIS = 15 * 60 * 1000L;
    private final Clock clock;
    private final Map<String, Doctor> doctors = Map.of(
        "dr-maya-rocha", new Doctor("dr-maya-rocha", "Dr. Maya Rocha", "Cardiology", "Cuiabá", 4.9, "btc_sim_maya"),
        "dr-lucas-nery", new Doctor("dr-lucas-nery", "Dr. Lucas Nery", "Dermatology", "Cuiabá", 4.7, "btc_sim_lucas"),
        "dr-ana-melo", new Doctor("dr-ana-melo", "Dr. Ana Melo", "Neurology", "Várzea Grande", 4.8, "btc_sim_ana")
    );
    private final Map<String, Slot> slots = Map.of(
        "slot-101", new Slot("slot-101", "dr-maya-rocha", "2027-01-11T13:00:00Z", 25000),
        "slot-102", new Slot("slot-102", "dr-maya-rocha", "2027-01-11T14:00:00Z", 25000),
        "slot-201", new Slot("slot-201", "dr-lucas-nery", "2027-01-12T13:00:00Z", 18000),
        "slot-301", new Slot("slot-301", "dr-ana-melo", "2027-01-13T15:00:00Z", 30000)
    );
    private final Map<String, Booking> bookings = new LinkedHashMap<>();
    private final Map<String, String> reservationBySlot = new HashMap<>();
    private final Map<String, Transfer> transfers = new HashMap<>();
    private final Set<String> usedTransactionIds = new HashSet<>();

    public BookingService() { this(Clock.systemUTC()); }
    BookingService(Clock clock) { this.clock = clock; }
    public List<Doctor> doctors(String q) { String term = Optional.ofNullable(q).orElse("").toLowerCase(); return doctors.values().stream().filter(d -> term.isBlank() || (d.name()+d.specialty()+d.city()).toLowerCase().contains(term)).toList(); }
    public List<Slot> slots() { return slots.values().stream().filter(slot -> !reservationBySlot.containsKey(slot.id())).toList(); }
    public List<Booking> bookings() { return List.copyOf(bookings.values()); }

    public synchronized Booking createBooking(String slotId, String patientAlias) {
        if (patientAlias == null || patientAlias.isBlank()) throw new DomainException("PATIENT_ALIAS_REQUIRED");
        Slot slot = Optional.ofNullable(slots.get(slotId)).orElseThrow(() -> new DomainException("UNKNOWN_SLOT"));
        if (reservationBySlot.containsKey(slotId)) throw new DomainException("SLOT_UNAVAILABLE");
        Doctor doctor = doctors.get(slot.doctorId()); String id = UUID.randomUUID().toString();
        Payment payment = new Payment("BTC_SIM", slot.priceSats(), doctor.wallet()+"_"+id.replace("-", "").substring(0, 12), Instant.now(clock).plusMillis(HOLD_MILLIS).toString(), 2, null);
        Booking booking = new Booking(id, slot.id(), doctor.id(), patientAlias.strip(), "AWAITING_PAYMENT", payment);
        bookings.put(id, booking); reservationBySlot.put(slotId, id); return booking;
    }
    public synchronized void recordTransfer(Transfer transfer) { transfers.put(transfer.id(), transfer); }
    public synchronized Booking confirmPayment(String bookingId, String transactionId) {
        Booking booking = Optional.ofNullable(bookings.get(bookingId)).orElseThrow(() -> new DomainException("UNKNOWN_BOOKING"));
        if (!booking.state().equals("AWAITING_PAYMENT")) throw new DomainException("BOOKING_NOT_PAYABLE");
        if (Instant.now(clock).isAfter(Instant.parse(booking.payment().expiresAt()))) throw new DomainException("PAYMENT_EXPIRED");
        if (usedTransactionIds.contains(transactionId)) throw new DomainException("DUPLICATE_TRANSACTION");
        Transfer transfer = Optional.ofNullable(transfers.get(transactionId)).orElseThrow(() -> new DomainException("TRANSACTION_NOT_FOUND"));
        if (!transfer.asset().equals(booking.payment().asset())) throw new DomainException("WRONG_ASSET");
        if (!transfer.to().equals(booking.payment().receivingAddress())) throw new DomainException("WRONG_RECIPIENT");
        if (transfer.amountSats() < booking.payment().amountSats()) throw new DomainException("INSUFFICIENT_AMOUNT");
        if (transfer.confirmations() < booking.payment().confirmationsRequired()) throw new DomainException("INSUFFICIENT_CONFIRMATIONS");
        usedTransactionIds.add(transactionId);
        Booking confirmed = new Booking(booking.id(), booking.slotId(), booking.doctorId(), booking.patientAlias(), "PAID_CONFIRMED", new Payment(booking.payment().asset(), booking.payment().amountSats(), booking.payment().receivingAddress(), booking.payment().expiresAt(), booking.payment().confirmationsRequired(), transactionId));
        bookings.put(bookingId, confirmed); return confirmed;
    }
    public record Doctor(String id, String name, String specialty, String city, double rating, String wallet) {}
    public record Slot(String id, String doctorId, String startsAt, long priceSats) {}
    public record Payment(String asset, long amountSats, String receivingAddress, String expiresAt, int confirmationsRequired, String transactionId) {}
    public record Booking(String id, String slotId, String doctorId, String patientAlias, String state, Payment payment) {}
    public record Transfer(String id, String to, long amountSats, int confirmations, String asset) {}
    public static class DomainException extends RuntimeException { DomainException(String message) { super(message); } }
}
