# Ticket Booking System (Concurrent with Seat Locking)

This is a simple Java console program demonstrating a concurrent ticket booking system with a seat locking mechanism and automatic lock expiry.

## Features
- Multiple seats managed in-memory
- Lock a seat for a user with timeout (configurable)
- Confirm booking only if the same user holds the lock
- Locks expire automatically (released) after timeout
- Demonstrates concurrency with multiple threads simulating users

## Files
- `TicketBookingSystem.java` - main Java source (contains all classes for simplicity)

## How to compile and run
Make sure you have JDK installed (Java 8+).

```bash
javac TicketBookingSystem.java
java TicketBookingSystem
```

You will see console output showing lock acquisition, confirmations, lock expirations, and final seat statuses.

## Notes
This is a simulation suitable for learning/assignment purposes. A production system would use persistent storage and more robust distributed locking (e.g., Redis, database row locks, or transactions).
