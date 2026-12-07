package pr6.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static pr6.booking.BookingTestData.at;
import static pr6.booking.BookingTestData.clockAt;
import static pr6.booking.BookingTestData.roomStore;
import static pr6.booking.BookingTestData.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

import org.junit.jupiter.api.Test;

import pr6.booking.BookingService.Booking;
import pr6.booking.BookingService.Status;

class BookingApiTest {
    @Test
    void createAndFind() {
        var service = service(roomStore());
        Booking booking = service.create("oak", "anna", at(10, 0), at(11, 0));
        assertEquals(booking, service.get(booking.id()));
        assertEquals(Status.ACTIVE, booking.status());
        assertEquals("oak", booking.roomId());
        assertEquals("anna", booking.userId());
        assertEquals(at(10, 0), booking.start());
        assertEquals(at(11, 0), booking.end());
        assertThrows(NoSuchElementException.class, () -> service.get("unknown"));
    }

    @Test
    void listAndConflict() {
        var service = service(roomStore());
        Booking later = service.create("oak", "anna", at(11, 0), at(12, 0));
        Booking earlier = service.create("oak", "anna", at(10, 0), at(11, 0));
        service.create("pine", "egor", at(10, 0), at(11, 0));
        assertThrows(IllegalStateException.class, () -> service.create("oak", "egor", at(10, 30), at(11, 30)));
        assertEquals(List.of(earlier, later), service.listRoom("oak"));
    }

    @Test
    void cancelAndReuse() {
        var service = service(roomStore());
        Booking first = service.create("oak", "anna", at(10, 0), at(11, 0));
        Booking cancelled = service.cancel(first.id(), "anna");
        assertEquals(Status.CANCELLED, cancelled.status());
        Booking second = service.create("oak", "egor", at(10, 0), at(11, 0));
        assertEquals(Status.ACTIVE, second.status());
        assertEquals(cancelled, service.get(first.id()));
        List<Booking> history = service.listRoom("oak");
        assertEquals(2, history.size());
        assertEquals(Set.of(cancelled, second), Set.copyOf(history));
        assertThrows(IllegalStateException.class, () -> service.cancel(first.id(), "anna"));
    }

    @Test
    void cancelRestrictions() {
        BookingStore store = roomStore();
        var service = service(store);
        Booking booking = service.create("oak", "anna", at(10, 0), at(11, 0));
        assertThrows(IllegalStateException.class, () -> service.cancel(booking.id(), "egor"));
        for (LocalDateTime now : List.of(at(10, 0), at(10, 1))) {
            var lateService = new BookingService(store, (u, b, r, s, e) -> {}, clockAt(now));
            assertThrows(IllegalStateException.class, () -> lateService.cancel(booking.id(), "anna"));
        }
        assertEquals(Status.ACTIVE, service.get(booking.id()).status());
    }
}
