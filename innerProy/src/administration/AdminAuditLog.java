
package administration;

import administration.permission.AdminPermission;

import java.time.Clock;
import java.time.Instant;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public final class AdminAuditLog {

    public enum Event {

        CONTEXT_OPENED,

        CONTEXT_CLOSED,

        LOGIN_GRANTED,

        LOGIN_DENIED,

        LOGOUT_GRANTED,

        LOGOUT_DENIED,

        SESSION_REJECTED,

        PERMISSION_GRANTED,

        PERMISSION_DENIED
    }

    public record Entry(

            Instant timestamp,

            Event event,

            String accountId,

            AdminPermission permission

    ) {}

    private static final int DEFAULT_CAPACITY = 512;

    private final int capacity;

    private final Clock clock;

    private final Deque<Entry> entries =
            new ArrayDeque<>();

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    public AdminAuditLog() {

        this(DEFAULT_CAPACITY, Clock.systemUTC());
    }

    public AdminAuditLog(int capacity) {

        this(capacity, Clock.systemUTC());
    }

    public AdminAuditLog(
            int capacity,
            Clock clock
    ) {

        if (capacity <= 0) {

            throw new IllegalArgumentException(
                    "Audit capacity must be positive."
            );
        }

        this.capacity = capacity;

        this.clock = Objects.requireNonNull(clock);
    }

    // =====================================================
    // RECORD EVENT
    // =====================================================

    synchronized void record(

            Event event,

            AdminIdentity identity,

            AdminPermission permission
    ) {

        Objects.requireNonNull(event);

        String accountId = identity == null

                ? "UNKNOWN"

                : identity.accountId();

        Entry entry = new Entry(

                clock.instant(),

                event,

                accountId,

                permission
        );

        while (entries.size() >= capacity) {

            entries.removeFirst();
        }

        entries.addLast(entry);
    }

    // =====================================================
    // READ EVENTS
    // =====================================================

    synchronized List<Entry> snapshot() {

        return List.copyOf(entries);
    }

    synchronized int size() {

        return entries.size();
    }

    public int getCapacity() {

        return capacity;
    }

    // =====================================================
    // AUDIT REPORT
    // =====================================================

    synchronized String getReport() {

        StringBuilder report =
                new StringBuilder();

        report.append("""

                ========================================
                ADMINISTRATIVE AUDIT LOG
                ========================================

                """);

        report.append("RETAINED EVENTS: ")

                .append(entries.size())

                .append(" / ")

                .append(capacity)

                .append("\n\n");

        for (Entry entry : entries) {

            report.append("[")

                    .append(entry.timestamp())

                    .append("]\n");

            report.append("EVENT: ")

                    .append(entry.event())

                    .append("\n");

            report.append("ACCOUNT: ")

                    .append(entry.accountId())

                    .append("\n");

            if (entry.permission() != null) {

                report.append("PERMISSION: ")

                        .append(entry.permission())

                        .append("\n");
            }

            report.append("\n");
        }

        report.append("""

                ========================================
                """);

        return report.toString();
    }
}
