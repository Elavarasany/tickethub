package com.example.tickethub;

import com.example.tickethub.entity.Booking;
import com.example.tickethub.entity.Event;
import com.example.tickethub.entity.Seat;
import com.example.tickethub.repository.BookingRepository;
import com.example.tickethub.repository.EventRepository;
import com.example.tickethub.repository.SeatRepository;
import com.example.tickethub.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BookingAccessSecurityTests {

    private BookingRepository bookingRepository;
    private EventRepository eventRepository;
    private SeatRepository seatRepository;
    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        bookingRepository = mock(BookingRepository.class);
        eventRepository = mock(EventRepository.class);
        seatRepository = mock(SeatRepository.class);
        bookingService = new BookingService(bookingRepository, eventRepository, seatRepository);
    }

    @Test
    void bookingCanOnlyBeRetrievedWithItsPrivateAccessCode() {
        LocalDate date = LocalDate.of(2026, 12, 20);
        Event event = mock(Event.class);
        Seat seat = mock(Seat.class);
        when(seat.getPrice()).thenReturn(250.0);
        when(seat.isBooked()).thenReturn(false);
        when(seat.getSeatNumber()).thenReturn("A1");
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event));
        when(seatRepository.lockSelectedSeats(eq(10L), eq(date), eq("18:00"), anyList()))
                .thenReturn(List.of(seat));
        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> {
                    Booking saved = invocation.getArgument(0);
                    Field id = Booking.class.getDeclaredField("id");
                    id.setAccessible(true);
                    id.set(saved, 1L);
                    return saved;
                });

        BookingService.BookingCreationResult created = bookingService.createBooking(
                "Test Customer", "customer@example.com", "9876543210",
                10L, date, "18:00", List.of("A1"));

        assertNotNull(created.accessCode());
        assertTrue(created.accessCode().length() >= 40);
        assertNotNull(created.booking().getAccessCodeHash());
        assertNotEquals(created.accessCode(), created.booking().getAccessCodeHash());

        when(bookingRepository.findById(anyLong()))
                .thenReturn(Optional.of(created.booking()));

        assertSame(created.booking(), bookingService.getBooking(
                created.booking().getId(), created.accessCode()));
        assertThrows(IllegalArgumentException.class,
                () -> bookingService.getBooking(created.booking().getId(), "wrong-code"));
        assertThrows(IllegalArgumentException.class,
                () -> bookingService.getBooking(created.booking().getId(), null));
    }

    @Test
    void legacyBookingWithoutAccessCodeCannotBeRetrieved() {
        Booking legacyBooking = new Booking();
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(legacyBooking));

        assertThrows(IllegalArgumentException.class,
                () -> bookingService.getBooking(5L, "any-code"));
    }
}