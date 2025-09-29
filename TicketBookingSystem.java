import java.util.concurrent.*;
import java.util.*;
import java.time.*;

class Seat {
    private final int id;
    private boolean booked = false;

    public Seat(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public boolean isBooked() {
        return booked;
    }

    public void setBooked(boolean booked) {
        this.booked = booked;
    }

    @Override
    public String toString() {
        return "Seat{" + "id=" + id + ", booked=" + booked + '}';
    }
}

class BookingSystem {
    private final Map<Integer, Seat> seats = new HashMap<>();
    private final ConcurrentMap<Integer, String> locks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, ScheduledFuture<?>> timers = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final long lockTimeoutSeconds;

    public BookingSystem(int seatCount, long lockTimeoutSeconds) {
        for (int i = 1; i <= seatCount; i++) seats.put(i, new Seat(i));
        this.lockTimeoutSeconds = lockTimeoutSeconds;
    }

    public boolean lockSeat(int seatId, String user) {
        Seat seat = seats.get(seatId);
        if (seat == null) return false;
        synchronized (seat) {
            if (seat.isBooked()) return false;
            if (locks.containsKey(seatId)) return false;
            locks.put(seatId, user);
            ScheduledFuture<?> future = scheduler.schedule(() -> {
                releaseLockInternal(seatId, user);
            }, lockTimeoutSeconds, TimeUnit.SECONDS);
            timers.put(seatId, future);
            System.out.printf("%s locked seat %d at %s (timeout %ds)%n", user, seatId, LocalTime.now(), lockTimeoutSeconds);
            return true;
        }
    }

    public boolean confirmBooking(int seatId, String user) {
        Seat seat = seats.get(seatId);
        if (seat == null) return false;
        synchronized (seat) {
            String owner = locks.get(seatId);
            if (Objects.equals(owner, user) && !seat.isBooked()) {
                seat.setBooked(true);
                cancelTimer(seatId);
                locks.remove(seatId);
                System.out.printf("%s confirmed booking for seat %d at %s%n", user, seatId, LocalTime.now());
                return true;
            } else {
                System.out.printf("%s failed to confirm seat %d (owner=%s, booked=%s)%n", user, seatId, owner, seat.isBooked());
                return false;
            }
        }
    }

    public boolean releaseLock(int seatId, String user) {
        Seat seat = seats.get(seatId);
        if (seat == null) return false;
        synchronized (seat) {
            String owner = locks.get(seatId);
            if (Objects.equals(owner, user)) {
                releaseLockInternal(seatId, user);
                System.out.printf("%s manually released lock for seat %d at %s%n", user, seatId, LocalTime.now());
                return true;
            } else {
                return false;
            }
        }
    }

    private void releaseLockInternal(int seatId, String user) {
        Seat seat = seats.get(seatId);
        if (seat == null) return;
        synchronized (seat) {
            String owner = locks.get(seatId);
            if (Objects.equals(owner, user) || owner == null) {
                cancelTimer(seatId);
                locks.remove(seatId);
                System.out.printf("Lock on seat %d released (owner was: %s) at %s%n", seatId, owner, LocalTime.now());
            }
        }
    }

    private void cancelTimer(int seatId) {
        ScheduledFuture<?> f = timers.remove(seatId);
        if (f != null) f.cancel(false);
    }

    public void printStatus() {
        System.out.println("Current Seats Status:");
        for (Seat s : seats.values()) {
            String lockOwner = locks.get(s.getId());
            System.out.printf("Seat %2d : booked=%-5s  lock=%s%n", s.getId(), s.isBooked(), lockOwner);
        }
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }
}

public class TicketBookingSystem {
    public static void main(String[] args) throws InterruptedException {
        BookingSystem system = new BookingSystem(10, 8); // 10 seats, 8s lock timeout

        Runnable userFlow1 = () -> {
            String user = "Alice";
            try {
                if (system.lockSeat(3, user)) {
                    Thread.sleep(3000); // think time
                    system.confirmBooking(3, user);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        Runnable userFlow2 = () -> {
            String user = "Bob";
            try {
                Thread.sleep(1000); // Bob arrives later
                if (system.lockSeat(3, user)) {
                    Thread.sleep(1000);
                    system.confirmBooking(3, user);
                } else {
                    System.out.printf("%s couldn't lock seat 3, will try seat 4%n", user);
                    if (system.lockSeat(4, user)) {
                        Thread.sleep(2000);
                        system.confirmBooking(4, user);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        Runnable userFlow3 = () -> {
            String user = "Charlie";
            try {
                Thread.sleep(2000);
                if (system.lockSeat(5, user)) {
                    Thread.sleep(10000); // waits longer than timeout, so lock will expire
                    system.confirmBooking(5, user);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        ExecutorService exec = Executors.newFixedThreadPool(3);
        exec.submit(userFlow1);
        exec.submit(userFlow2);
        exec.submit(userFlow3);

        exec.shutdown();
        exec.awaitTermination(30, TimeUnit.SECONDS);

        System.out.println();
        system.printStatus();
        system.shutdown();
    }
}
