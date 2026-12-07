package pr6.booking;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import pr6.booking.BookingService.Booking;
import pr6.booking.BookingService.Room;
import pr6.booking.BookingService.Status;

public final class BookingStore {
    private static final int FORMAT_VERSION = 1;

    private final Path file;
    private final Map<String, Room> rooms = new HashMap<>();
    private final Map<String, Booking> bookings = new HashMap<>();

    private BookingStore(Path file) {
        this.file = file;
    }

    public static BookingStore inMemory() {
        return new BookingStore(null);
    }

    public static BookingStore open(Path path) throws IOException {
        BookingStore store = new BookingStore(path.toAbsolutePath());
        if (Files.notExists(store.file)) {
            return store;
        }
        try (var input = new DataInputStream(Files.newInputStream(store.file))) {
            if (input.readInt() != FORMAT_VERSION) {
                throw new IOException("Unsupported booking data format");
            }
            int roomCount = input.readInt();
            for (int index = 0; index < roomCount; index++) {
                Room room = new Room(input.readUTF(), input.readUTF());
                store.rooms.put(room.id(), room);
            }
            int bookingCount = input.readInt();
            for (int index = 0; index < bookingCount; index++) {
                Booking booking = new Booking(input.readUTF(), input.readUTF(), input.readUTF(),
                        LocalDateTime.parse(input.readUTF()), LocalDateTime.parse(input.readUTF()),
                        Status.valueOf(input.readUTF()));
                store.bookings.put(booking.id(), booking);
            }
        }
        return store;
    }

    public synchronized void addRoom(Room room) {
        if (room.id() == null || room.id().isBlank() || room.name() == null || room.name().isBlank()) {
            throw new IllegalArgumentException("Room requires an ID and name");
        }
        if (rooms.containsKey(room.id())) {
            throw new IllegalArgumentException("Room already exists: " + room.id());
        }
        var updatedRooms = new HashMap<>(rooms);
        updatedRooms.put(room.id(), room);
        persist(updatedRooms, bookings);
        rooms.put(room.id(), room);
    }

    synchronized void save(Booking booking) {
        var updatedBookings = new HashMap<>(bookings);
        updatedBookings.put(booking.id(), booking);
        persist(rooms, updatedBookings);
        bookings.put(booking.id(), booking);
    }

    synchronized Booking get(String bookingId) {
        Booking booking = bookings.get(bookingId);
        if (booking == null) {
            throw new NoSuchElementException("Unknown booking: " + bookingId);
        }
        return booking;
    }

    synchronized List<Booking> list(String roomId) {
        if (!rooms.containsKey(roomId)) {
            throw new NoSuchElementException("Unknown room: " + roomId);
        }
        return bookings.values().stream()
                .filter(booking -> booking.roomId().equals(roomId))
                .sorted(Comparator.comparing(Booking::start).thenComparing(Booking::id))
                .toList();
    }

    private void persist(Map<String, Room> updatedRooms, Map<String, Booking> updatedBookings) {
        if (file == null) {
            return;
        }
        try {
            Path temporary = Files.createTempFile(file.getParent(), "booking-", ".tmp");
            try {
                try (var output = new DataOutputStream(Files.newOutputStream(temporary))) {
                    output.writeInt(FORMAT_VERSION);
                    output.writeInt(updatedRooms.size());
                    for (Room room : updatedRooms.values()) {
                        output.writeUTF(room.id());
                        output.writeUTF(room.name());
                    }
                    output.writeInt(updatedBookings.size());
                    for (Booking booking : updatedBookings.values()) {
                        output.writeUTF(booking.id());
                        output.writeUTF(booking.roomId());
                        output.writeUTF(booking.userId());
                        output.writeUTF(booking.start().toString());
                        output.writeUTF(booking.end().toString());
                        output.writeUTF(booking.status().name());
                    }
                }
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
