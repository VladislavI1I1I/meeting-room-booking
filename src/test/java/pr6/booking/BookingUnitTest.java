package pr6.booking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static pr6.booking.BookingTestData.at;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class BookingUnitTest {
    @Test
    void openingAndClosing() {
        BookingService.validateInterval(at(8, 0), at(8, 45));
        BookingService.validateInterval(at(19, 15), at(20, 0));
    }

    @Test
    void outsideWorkingDay() {
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(at(7, 59), at(8, 44)));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(at(19, 16), at(20, 1)));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(at(19, 0), at(8, 0).plusDays(1)));
    }

    @Test
    void durationLimits() {
        LocalDateTime start = at(13, 0);
        BookingService.validateInterval(start, start.plusMinutes(30));
        BookingService.validateInterval(start, start.plusHours(2));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(start, start.plusMinutes(30).minusSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(start, start.plusHours(2).plusSeconds(1)));
    }

    @Test
    void orderedEndpoints() {
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(at(10, 0), at(10, 0)));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateInterval(at(10, 0), at(9, 0)));
    }

    @Test
    void adjacentIntervals() {
        assertFalse(BookingService.overlaps(at(14, 0), at(15, 0), at(15, 0), at(16, 0)));
        assertFalse(BookingService.overlaps(at(15, 0), at(16, 0), at(14, 0), at(15, 0)));
        assertTrue(BookingService.overlaps(at(14, 0), at(15, 0), at(15, 0).minusSeconds(1), at(16, 0)));
    }
}
