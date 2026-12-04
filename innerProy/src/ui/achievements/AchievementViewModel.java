package ui.achievements;

import achievements.Achievement;
import achievements.AchievementCatalogue;
import achievements.AchievementLevel;
import achievements.AchievementManager;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** A presentation-only snapshot. Locked secrets never carry identifying information. */
public record AchievementViewModel(
        String name, String category, String description, boolean secret, boolean masked,
        AchievementLevel level, boolean completed, long progress,
        List<Tier> tiers, BufferedImage icon, BufferedImage border
) {
    public record Tier(AchievementLevel level, String name, String description, long requirement) {}

    public AchievementViewModel {
        tiers = List.copyOf(tiers);
    }

    public static AchievementViewModel from(Achievement achievement) {
        Objects.requireNonNull(achievement);
        if (!achievement.isVisible()) {
            return new AchievementViewModel("Classified achievement", "Classified",
                    "Discover this achievement through gameplay.", true, true,
                    AchievementLevel.LOCKED, false, 0, List.of(), null, null);
        }
        List<Tier> tiers = achievement.getDefinition().tiers().stream()
                .map(t -> new Tier(t.level(), t.name(), t.description(), t.requirement())).toList();
        return new AchievementViewModel(achievement.getName(), achievement.getCategory(),
                achievement.getDescription(), achievement.isHidden(), false,
                achievement.getLevel(), achievement.isCompleted(), achievement.getProgress(), tiers,
                achievement.getIconPath().map(AchievementViewModel::loadImage).orElse(null),
                achievement.getBorderPath().map(AchievementViewModel::loadImage).orElse(null));
    }

    public Optional<Tier> nextTier() {
        return tiers.stream().filter(t -> t.level().isHigherThan(level)).findFirst();
    }

    public Optional<Tier> currentTier() {
        return tiers.stream().filter(t -> t.level() == level).findFirst();
    }

    public double progressFraction() {
        if (masked) return 0;
        if (completed) return 1;
        long requirement = nextTier().map(Tier::requirement).orElse(0L);
        return requirement == 0 ? 0 : Math.min(1.0, (double) progress / requirement);
    }

    public String searchableText() {
        if (masked) return "classified achievement";
        StringBuilder text = new StringBuilder(name).append(' ').append(category).append(' ').append(description);
        for (Tier tier : tiers) text.append(' ').append(tier.name()).append(' ').append(tier.description());
        return text.toString().toLowerCase(Locale.ROOT);
    }

    private static BufferedImage loadImage(String resource) {
        for (Path path : List.of(utils.AppPaths.resolve("innerProy", resource), utils.AppPaths.resolve(resource))) {
            if (!Files.isRegularFile(path)) continue;
            try {
                BufferedImage original = ImageIO.read(path.toFile());
                if (original == null) continue;
                // Bound retained image memory; actual catalogue assets can be large.
                double scale = Math.min(1.0, 144.0 / Math.max(original.getWidth(), original.getHeight()));
                int width = Math.max(1, (int) Math.round(original.getWidth() * scale));
                int height = Math.max(1, (int) Math.round(original.getHeight() * scale));
                BufferedImage thumbnail = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                var g = thumbnail.createGraphics();
                try {
                    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                            java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(original, 0, 0, width, height, null);
                } finally { g.dispose(); }
                return thumbnail;
            } catch (IOException ignored) { /* Fallback emblem remains available. */ }
        }
        return null;
    }

    public record Snapshot(List<AchievementViewModel> entries, int unlockedFamilies,
                           int completedFamilies, int unlockedMilestones, int totalMilestones,
                           int collectibleUnlocked, int collectibleTotal) {
        public Snapshot { entries = List.copyOf(entries); }
        public double completionFraction() {
            return totalMilestones == 0 ? 0 : (double) unlockedMilestones / totalMilestones;
        }
    }

    /** Call outside Swing EDT. One DAO query, then a catalogue-backed projection. */
    public static Snapshot load(AchievementManager manager, UUID playerId) throws Exception {
        return snapshot(manager.getCatalogue(), manager.getAchievementModels(playerId));
    }

    public static Snapshot snapshot(AchievementCatalogue catalogue, List<Achievement> models) {
        Map<String, Achievement> byCode = new HashMap<>();
        for (Achievement model : models) {
            if (byCode.put(model.getCode(), model) != null) {
                throw new IllegalStateException("Duplicate achievement model: " + model.getCode());
            }
        }
        List<AchievementViewModel> entries = new ArrayList<>();
        int unlocked = 0, completed = 0, milestones = 0, collectible = 0;
        for (var definition : catalogue.getAll()) {
            Achievement model = byCode.get(definition.code());
            if (model == null) throw new IllegalStateException("Missing registered achievement: " + definition.code());
            entries.add(from(model));
            if (model.isUnlocked()) unlocked++;
            if (model.isCompleted()) completed++;
            milestones += model.getUnlockedMilestones();
            if (!definition.code().equals("TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED")) {
                collectible += model.getUnlockedMilestones();
            }
        }
        entries.sort(Comparator.comparing(AchievementViewModel::masked));
        return new Snapshot(entries, unlocked, completed, milestones, catalogue.getMilestoneCount(),
                collectible, catalogue.getCollectibleMilestoneCount());
    }
}
