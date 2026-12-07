package pr6.booking;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import pr6.booking.BookingService.Room;

class BookingTestData {
    record Message(String user, String booking, String room, LocalDateTime start, LocalDateTime end) {}

    static BookingService service(BookingStore store) {
        return new BookingService(store, (user, booking, room, start, end) -> {}, clockAt(at(9, 0)));
    }

    static BookingStore roomStore() {
        return addRooms(BookingStore.inMemory());
    }

    static BookingStore openWithRooms(Path file) throws IOException {
        return addRooms(BookingStore.open(file));
    }

    static BookingStore addRooms(BookingStore store) {
        store.addRoom(new Room("oak", "Дуб"));
        store.addRoom(new Room("pine", "Сосна"));
        return store;
    }

    static BookingService service(BookingStore store, List<Message> messages) {
        return new BookingService(store, (u, b, r, s, e) -> messages.add(new Message(u, b, r, s, e)),
                clockAt(at(9, 0)));
    }

    static Clock clockAt(LocalDateTime time) {
        return Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 15, hour, minute);
    }
}
