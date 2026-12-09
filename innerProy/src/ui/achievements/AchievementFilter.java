package ui.achievements;

import java.util.*;

/**
 * Represents the achievement filter.
 */
public final class AchievementFilter {
    /**
     * Creates a new <code>AchievementFilter</code>.
     */
    private AchievementFilter() {}

    /**
     * Enumerates the supported status.
     */
    public enum Status {
        /** Enumeration value for all. */
        ALL("All statuses"), /** Enumeration value for locked. */ LOCKED("Locked"), /** Enumeration value for unlocked. */ UNLOCKED("Unlocked"), /** Enumeration value for completed. */ COMPLETED("Completed"), /** Enumeration value for secret. */ SECRET("Secret");
        /** Label stored as <code>String</code>. */
        private final String label;
        /**
         * Creates a new <code>Status</code>.
         * Updates <code>this.label</code>.
         *
         * @param label label (<code>String</code>)
         */
        Status(String label) { this.label = label; }
        /**
         * Returns a string representation of this object.
         * Reads <code>label</code>.
         *
         * @return string representation of this object
         */
        @Override public String toString() { return label; }
    }
    /**
     * Enumerates the supported sort.
     */
    public enum Sort {
        /** Enumeration value for catalogue. */
        CATALOGUE("Catalogue order"), /** Enumeration value for name. */ NAME("Name A–Z"), /** Enumeration value for tier. */ TIER("Highest tier"), /** Enumeration value for progress. */ PROGRESS("Closest to next tier");
        /** Label stored as <code>String</code>. */
        private final String label;
        /**
         * Creates a new <code>Sort</code>.
         * Updates <code>this.label</code>.
         *
         * @param label label (<code>String</code>)
         */
        Sort(String label) { this.label = label; }
        /**
         * Returns a string representation of this object.
         * Reads <code>label</code>.
         *
         * @return string representation of this object
         */
        @Override public String toString() { return label; }
    }
    /** All categories stored as <code>String</code>. */
    public static final String ALL_CATEGORIES = "All categories";

    /**
     * Returns the result of the categories operation.
     *
     * @param entries entries (<code>List&lt;AchievementViewModel&gt;</code>)
     * @return the resulting <code>String[]</code> value
     */
    public static String[] categories(List<AchievementViewModel> entries) {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (var entry : entries) if (!entry.masked()) names.add(entry.category());
        List<String> result = new ArrayList<>();
        result.add(ALL_CATEGORIES);
        result.addAll(names);
        return result.toArray(String[]::new);
    }

    /**
     * Applies the value or state handled by this method.
     *
     * @param entries entries (<code>List&lt;AchievementViewModel&gt;</code>)
     * @param query query (<code>String</code>)
     * @param category category (<code>String</code>)
     * @param status status (<code>Status</code>)
     * @param sort sort (<code>Sort</code>)
     * @return the resulting <code>List&lt;AchievementViewModel&gt;</code> value
     */
    public static List<AchievementViewModel> apply(List<AchievementViewModel> entries,
            String query, String category, Status status, Sort sort) {
        String term = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        var result = new ArrayList<AchievementViewModel>();
        for (var entry : entries) {
            if (!ALL_CATEGORIES.equals(category) && (entry.masked() || !entry.category().equals(category))) continue;
            if (!entry.searchableText().contains(term)) continue;
            boolean matches = switch (status) {
                case ALL -> true;
                case LOCKED -> !entry.level().isUnlocked();
                case UNLOCKED -> entry.level().isUnlocked();
                case COMPLETED -> entry.completed();
                case SECRET -> entry.secret();
            };
            if (matches) result.add(entry);
        }
        Comparator<AchievementViewModel> byName = Comparator.comparing(AchievementViewModel::name, String.CASE_INSENSITIVE_ORDER);
        switch (sort) {
            case NAME -> result.sort(Comparator.comparing(AchievementViewModel::masked).thenComparing(byName));
            case TIER -> result.sort(Comparator.comparing(AchievementViewModel::masked)
                    .thenComparing(Comparator.comparingInt((AchievementViewModel a) -> a.level().getRank()).reversed())
                    .thenComparing(byName));
            case PROGRESS -> result.sort(Comparator.comparing(AchievementViewModel::masked)
                    .thenComparing(AchievementViewModel::completed)
                    .thenComparing(Comparator.comparingDouble(AchievementViewModel::progressFraction).reversed())
                    .thenComparing(byName));
            case CATALOGUE -> { /* Preserve catalogue order. */ }
        }
        return List.copyOf(result);
    }
}
