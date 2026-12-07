package pr6.booking;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static pr6.booking.BookingTestData.at;
import static pr6.booking.BookingTestData.clockAt;
import static pr6.booking.BookingTestData.openWithRooms;
import static pr6.booking.BookingTestData.service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pr6.booking.BookingService.Booking;
import pr6.booking.BookingService.NotificationFailed;
import pr6.booking.BookingService.Status;
import pr6.booking.BookingTestData.Message;

class BookingSystemTest {
    @TempDir
    Path directory;

    @Test
    void reopen() throws Exception {
        Path file = directory.resolve("rooms.booking-db");
        var savedAtNotification = new ArrayList<Booking>();
        var store = openWithRooms(file);
        var service = new BookingService(store, (user, id, room, start, end) -> {
            BookingStore reopened = assertDoesNotThrow(() -> BookingStore.open(file));
            savedAtNotification.add(reopened.get(id));
        }, clockAt(at(9, 0)));

        Booking booking = service.create("pine", "anna", at(9, 15), at(9, 45));

        assertEquals(List.of(booking), savedAtNotification);
        var reopened = service(BookingStore.open(file));
        assertEquals(booking, reopened.get(booking.id()));
        assertEquals(List.of(booking), reopened.listRoom("pine"));
        assertEquals(List.of(), reopened.listRoom("oak"));
    }

    @Test
    void reuseAfterReload() throws Exception {
        Path file = directory.resolve("rooms.booking-db");
        var messages = new ArrayList<Message>();
        var initial = service(openWithRooms(file), messages);
        Booking first = initial.create("oak", "anna", at(10, 0), at(11, 0));
        initial.cancel(first.id(), "anna");
        var reopened = service(BookingStore.open(file), messages);
        Booking second = reopened.create("oak", "egor", at(10, 0), at(11, 0));
        var saved = service(BookingStore.open(file), messages);
        assertEquals(Status.CANCELLED, saved.get(first.id()).status());
        assertEquals(Status.ACTIVE, saved.get(second.id()).status());
        assertEquals(2, saved.listRoom("oak").size());
        assertEquals(2, messages.size());
    }

    @Test
    void concurrentRequests() throws Exception {
        Path file = directory.resolve("rooms.booking-db");
        var calls = new AtomicInteger();
        var service = new BookingService(openWithRooms(file),
                (u, b, r, s, e) -> calls.incrementAndGet(), clockAt(at(9, 0)));
        var start = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var first = workers.submit(() -> reserveTogether(service, "anna", start));
            var second = workers.submit(() -> reserveTogether(service, "egor", start));
            start.countDown();
            assertEquals(1, first.get(5, TimeUnit.SECONDS) + second.get(5, TimeUnit.SECONDS));
            assertEquals(1, service(BookingStore.open(file)).listRoom("oak").size());
            assertEquals(1, calls.get());
        } finally {
            workers.shutdownNow();
        }
    }

    private static int reserveTogether(BookingService service, String user, CountDownLatch start)
            throws InterruptedException {
        start.await();
        try {
            service.create("oak", user, at(10, 0), at(11, 0));
            return 1;
        } catch (IllegalStateException conflict) {
            return 0;
        }
    }

    @Test
    void notificationFailure() throws Exception {
        Path file = directory.resolve("rooms.booking-db");
        var service = new BookingService(openWithRooms(file), (u, b, r, s, e) -> {
            throw new IllegalStateException("Notifications unavailable");
        }, clockAt(at(9, 0)));
        var failure = assertThrows(NotificationFailed.class,
                () -> service.create("pine", "anna", at(11, 0), at(12, 0)));
        var reopened = service(BookingStore.open(file));
        assertEquals(Status.ACTIVE, reopened.get(failure.bookingId()).status());
    }
}
