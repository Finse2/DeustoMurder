
package administration;

import administration.permission.AdminPermission;

import java.time.Clock;
import java.time.Instant;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Represents the admin audit log.
 */
public final class AdminAuditLog {

    /**
     * Enumerates the supported event.
     */
    public enum Event {

        /** Enumeration value for context opened. */
        CONTEXT_OPENED,

        /** Enumeration value for context closed. */
        CONTEXT_CLOSED,

        /** Enumeration value for login granted. */
        LOGIN_GRANTED,

        /** Enumeration value for login denied. */
        LOGIN_DENIED,

        /** Enumeration value for logout granted. */
        LOGOUT_GRANTED,

        /** Enumeration value for logout denied. */
        LOGOUT_DENIED,

        /** Enumeration value for session rejected. */
        SESSION_REJECTED,

        /** Enumeration value for permission granted. */
        PERMISSION_GRANTED,

        /** Enumeration value for permission denied. */
        PERMISSION_DENIED
    }

    /**
     * Represents the data record for entry.
     * @param timestamp timestamp (<code>Instant</code>)
     * @param event event (<code>Event</code>)
     * @param accountId account ID (<code>String</code>)
     * @param permission permission (<code>AdminPermission</code>)
     */
    public record Entry(

            Instant timestamp,

            Event event,

            String accountId,

            AdminPermission permission

    ) {}

    /** Default capacity stored as <code>int</code>. */
    private static final int DEFAULT_CAPACITY = 512;

    /** Capacity stored as <code>int</code>. */
    private final int capacity;

    /** Clock stored as <code>Clock</code>. */
    private final Clock clock;

    /** Entries stored as <code>Deque&lt;Entry&gt;</code>. */
    private final Deque<Entry> entries =
            new ArrayDeque<>();

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    /**
     * Creates a new <code>AdminAuditLog</code>.
     */
    public AdminAuditLog() {

        this(DEFAULT_CAPACITY, Clock.systemUTC());
    }

    /**
     * Creates a new <code>AdminAuditLog</code>.
     *
     * @param capacity capacity (<code>int</code>)
     */
    public AdminAuditLog(int capacity) {

        this(capacity, Clock.systemUTC());
    }

    /**
     * Creates a new <code>AdminAuditLog</code>.
     *
     * @param capacity capacity (<code>int</code>)
     * @param clock clock (<code>Clock</code>)
     */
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

    /**
     * Records the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param event event (<code>Event</code>)
     * @param identity identity (<code>AdminIdentity</code>)
     * @param permission permission (<code>AdminPermission</code>)
     */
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

    /**
     * Returns the result of <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>List&lt;Entry&gt;</code> value
     */
    synchronized List<Entry> snapshot() {

        return List.copyOf(entries);
    }

    /**
     * Returns the result of <code>entries.size</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>int</code> value
     */
    synchronized int size() {

        return entries.size();
    }

    /**
     * Returns the capacity.
     * Reads <code>capacity</code>.
     *
     * @return the capacity
     */
    public int getCapacity() {

        return capacity;
    }

    // =====================================================
    // AUDIT REPORT
    // =====================================================

    /**
     * Returns the report.
     * Execution is synchronized on the method's monitor.
     *
     * @return the report
     */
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
