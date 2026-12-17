package com.healthchain.sandbox;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final BookingService service;
    ApiController(BookingService service) { this.service = service; }
    @GetMapping("/doctors") List<BookingService.Doctor> doctors(@RequestParam(required=false) String q) { return service.doctors(q); }
    @GetMapping("/slots") List<BookingService.Slot> slots() { return service.slots(); }
    @GetMapping("/bookings") List<BookingService.Booking> bookings() { return service.bookings(); }
    @PostMapping("/bookings") @ResponseStatus(HttpStatus.CREATED) BookingService.Booking book(@RequestBody CreateBooking body) { return service.createBooking(body.slotId(), body.patientAlias()); }
    @PostMapping("/simulated-transfers") @ResponseStatus(HttpStatus.CREATED) Map<String,String> transfer(@RequestBody BookingService.Transfer transfer) { service.recordTransfer(transfer); return Map.of("status", "RECORDED"); }
    @PostMapping("/bookings/{bookingId}/confirm") BookingService.Booking confirm(@PathVariable String bookingId, @RequestBody ConfirmPayment body) { return service.confirmPayment(bookingId, body.transactionId()); }
    @ExceptionHandler(BookingService.DomainException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) Map<String,String> domain(BookingService.DomainException e) { return Map.of("error", e.getMessage()); }
    record CreateBooking(String slotId, String patientAlias) {} record ConfirmPayment(String transactionId) {}
}
