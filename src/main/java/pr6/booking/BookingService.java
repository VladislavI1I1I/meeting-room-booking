package pr6.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class BookingService {
    public enum Status { ACTIVE, CANCELLED }

    public record Room(String id, String name) {}

    public record Booking(String id, String roomId, String userId,
                          LocalDateTime start, LocalDateTime end, Status status) {
        Booking cancelled() {
            return new Booking(id, roomId, userId, start, end, Status.CANCELLED);
        }
    }

    @FunctionalInterface
    public interface NotificationService {
        void bookingCreated(String userId, String bookingId, String roomId,
                            LocalDateTime start, LocalDateTime end);
    }

    public static final class NotificationFailed extends RuntimeException {
        private final String bookingId;

        NotificationFailed(String bookingId, RuntimeException cause) {
            super("Cannot notify about saved booking " + bookingId, cause);
            this.bookingId = bookingId;
        }

        public String bookingId() {
            return bookingId;
        }
    }

    private final BookingStore store;
    private final NotificationService notifications;
    private final Clock clock;

    public BookingService(BookingStore store, NotificationService notifications, Clock clock) {
        this.store = Objects.requireNonNull(store);
        this.notifications = Objects.requireNonNull(notifications);
        this.clock = Objects.requireNonNull(clock);
    }

    public Booking create(String roomId, String userId, LocalDateTime start, LocalDateTime end) {
        validateInterval(start, end);
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID is required");
        }
        Booking booking = new Booking(UUID.randomUUID().toString(), roomId, userId,
                start, end, Status.ACTIVE);

        synchronized (store) {
            boolean conflict = store.list(roomId).stream()
                    .anyMatch(existing -> existing.status() == Status.ACTIVE
                            && overlaps(start, end, existing.start(), existing.end()));
            if (conflict) {
                throw new IllegalStateException("Room is already booked for this interval");
            }
            store.save(booking);
        }

        try {
            notifications.bookingCreated(userId, booking.id(), roomId, start, end);
        } catch (RuntimeException failure) {
            throw new NotificationFailed(booking.id(), failure);
        }
        return booking;
    }

    public Booking get(String bookingId) {
        return store.get(bookingId);
    }

    public List<Booking> listRoom(String roomId) {
        return store.list(roomId);
    }

    public Booking cancel(String bookingId, String userId) {
        synchronized (store) {
            Booking booking = store.get(bookingId);
            if (!booking.userId().equals(userId) || booking.status() != Status.ACTIVE
                    || !LocalDateTime.now(clock).isBefore(booking.start())) {
                throw new IllegalStateException("Only the owner can cancel an active future booking");
            }
            Booking cancelled = booking.cancelled();
            store.save(cancelled);
            return cancelled;
        }
    }

    static void validateInterval(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new IllegalArgumentException("Start must be before end");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())
                || start.toLocalTime().isBefore(LocalTime.of(8, 0))
                || end.toLocalTime().isAfter(LocalTime.of(20, 0))) {
            throw new IllegalArgumentException("Use a single working day from 08:00 to 20:00");
        }
        Duration duration = Duration.between(start, end);
        if (duration.compareTo(Duration.ofMinutes(30)) < 0
                || duration.compareTo(Duration.ofHours(2)) > 0) {
            throw new IllegalArgumentException("Duration must be between 30 minutes and 2 hours");
        }
    }

    static boolean overlaps(LocalDateTime start, LocalDateTime end,
                            LocalDateTime otherStart, LocalDateTime otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end);
    }
}
