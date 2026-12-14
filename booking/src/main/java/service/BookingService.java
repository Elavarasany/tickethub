package com.example.tickethub.service;

import com.example.tickethub.entity.*;
import com.example.tickethub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

@Service
public class BookingService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    public BookingService(BookingRepository bookingRepository,
                          EventRepository eventRepository,
                          SeatRepository seatRepository) {
        this.bookingRepository = bookingRepository;
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    public record BookingCreationResult(Booking booking, String accessCode) {}

    @Transactional
    public BookingCreationResult createBooking(
            String name, String email, String phone, Long eventId,
            LocalDate date, String time, List<String> selectedSeats) {

        if (selectedSeats == null || selectedSeats.isEmpty()) {
            throw new IllegalArgumentException("Select at least one seat");
        }
        if (selectedSeats.stream().distinct().count() != selectedSeats.size()) {
            throw new IllegalArgumentException("Duplicate seats selected");
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));

        List<Seat> seats = seatRepository.lockSelectedSeats(eventId, date, time, selectedSeats);
        if (seats.size() != selectedSeats.size()) {
            throw new IllegalArgumentException("Some selected seats do not exist");
        }
        for (Seat seat : seats) {
            if (seat.isBooked()) {
                throw new IllegalArgumentException("Seat already booked: " + seat.getSeatNumber());
            }
        }

        double total = seats.stream().mapToDouble(Seat::getPrice).sum();
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String accessCode = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        Booking booking = new Booking();
        booking.setCustomerName(name);
        booking.setCustomerEmail(email);
        booking.setCustomerPhone(phone);
        booking.setEvent(event);
        booking.setEventDate(date);
        booking.setEventTime(time);
        booking.setSelectedSeats(String.join(",", selectedSeats));
        booking.setTicketQuantity(seats.size());
        booking.setTotalPrice(total);
        booking.setAccessCodeHash(hashAccessCode(accessCode));

        Booking savedBooking = bookingRepository.save(booking);
        for (Seat seat : seats) seat.setBooked(true);
        seatRepository.saveAll(seats);

        return new BookingCreationResult(savedBooking, accessCode);
    }

    @Transactional(readOnly = true)
    public Booking getBooking(Long id, String accessCode) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found or access denied"));

        if (accessCode == null || accessCode.isBlank() || booking.getAccessCodeHash() == null) {
            throw new IllegalArgumentException("Booking not found or access denied");
        }

        byte[] expected = booking.getAccessCodeHash().getBytes(StandardCharsets.US_ASCII);
        byte[] supplied = hashAccessCode(accessCode).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, supplied)) {
            throw new IllegalArgumentException("Booking not found or access denied");
        }
        return booking;
    }

    private String hashAccessCode(String accessCode) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(accessCode.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to secure booking access code", exception);
        }
    }
}