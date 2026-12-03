package ui.achievements;

import java.util.*;

public final class AchievementFilter {
    private AchievementFilter() {}

    public enum Status {
        ALL("All statuses"), LOCKED("Locked"), UNLOCKED("Unlocked"), COMPLETED("Completed"), SECRET("Secret");
        private final String label;
        Status(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    public enum Sort {
        CATALOGUE("Catalogue order"), NAME("Name A–Z"), TIER("Highest tier"), PROGRESS("Closest to next tier");
        private final String label;
        Sort(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    public static final String ALL_CATEGORIES = "All categories";

    public static String[] categories(List<AchievementViewModel> entries) {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (var entry : entries) if (!entry.masked()) names.add(entry.category());
        List<String> result = new ArrayList<>();
        result.add(ALL_CATEGORIES);
        result.addAll(names);
        return result.toArray(String[]::new);
    }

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
