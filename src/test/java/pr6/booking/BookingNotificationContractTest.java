package pr6.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static pr6.booking.BookingTestData.at;
import static pr6.booking.BookingTestData.clockAt;
import static pr6.booking.BookingTestData.roomStore;
import static pr6.booking.BookingTestData.service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import pr6.booking.BookingService.Booking;
import pr6.booking.BookingService.Status;
import pr6.booking.BookingTestData.Message;

class BookingNotificationContractTest {
    @Test
    void notificationArguments() {
        var messages = new ArrayList<Message>();
        var service = service(roomStore(), messages);
        Booking booking = service.create("oak", "anna", at(12, 15), at(13, 0));
        assertEquals(List.of(new Message("anna", booking.id(), "oak", at(12, 15), at(13, 0))), messages);
    }

    @Test
    void visibleOnNotification() {
        BookingStore store = roomStore();
        var calls = new AtomicInteger();
        var service = new BookingService(store, (user, id, room, start, end) -> {
            assertEquals(Status.ACTIVE, store.get(id).status());
            calls.incrementAndGet();
        }, clockAt(at(9, 0)));
        service.create("oak", "anna", at(12, 0), at(13, 0));
        assertEquals(1, calls.get());
    }

    @Test
    void invalidRequestDoesNotNotify() {
        var messages = new ArrayList<Message>();
        var service = service(roomStore(), messages);
        assertThrows(IllegalArgumentException.class, () -> service.create("oak", "anna", at(7, 45), at(8, 30)));
        assertEquals(List.of(), messages);
        assertEquals(List.of(), service.listRoom("oak"));
    }

    @Test
    void conflictingRequestDoesNotNotify() {
        var messages = new ArrayList<Message>();
        var service = service(roomStore(), messages);
        Booking existing = service.create("oak", "anna", at(12, 0), at(13, 0));
        assertThrows(IllegalStateException.class, () -> service.create("oak", "egor", at(12, 15), at(13, 15)));
        assertEquals(List.of(existing.id()), messages.stream().map(Message::booking).toList());
        assertEquals(List.of(existing), service.listRoom("oak"));
    }
}
