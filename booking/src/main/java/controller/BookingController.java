package com.example.tickethub.controller;

import com.example.tickethub.entity.Booking;
import com.example.tickethub.service.BookingService;
import com.example.tickethub.service.BookingService.BookingCreationResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    public record BookingRequest(
            String customerName,
            String customerEmail,
            String customerPhone,
            Long eventId,
            LocalDate eventDate,
            String eventTime,
            List<String> selectedSeats
    ) {}

    public record BookingResponse(
            Long id,
            String customerName,
            String customerEmail,
            String customerPhone,
            Object event,
            LocalDate eventDate,
            String eventTime,
            String selectedSeats,
            int ticketQuantity,
            double totalPrice,
            LocalDateTime bookingTime,
            String accessCode
    ) {
        static BookingResponse from(Booking booking, String accessCode) {
            return new BookingResponse(
                    booking.getId(), booking.getCustomerName(),
                    booking.getCustomerEmail(), booking.getCustomerPhone(),
                    booking.getEvent(), booking.getEventDate(),
                    booking.getEventTime(), booking.getSelectedSeats(),
                    booking.getTicketQuantity(), booking.getTotalPrice(),
                    booking.getBookingTime(), accessCode
            );
        }
    }

    @PostMapping
    public BookingResponse createBooking(@RequestBody BookingRequest request) {
        try {
            BookingCreationResult result = bookingService.createBooking(
                    request.customerName(), request.customerEmail(),
                    request.customerPhone(), request.eventId(),
                    request.eventDate(), request.eventTime(),
                    request.selectedSeats()
            );
            return BookingResponse.from(result.booking(), result.accessCode());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    @GetMapping("/{bookingId}")
    public BookingResponse getBooking(
            @PathVariable Long bookingId,
            @RequestHeader(value = "X-Booking-Access-Code", required = false) String accessCode) {
        try {
            return BookingResponse.from(bookingService.getBooking(bookingId, accessCode), null);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found or access denied");
        }
    }
}