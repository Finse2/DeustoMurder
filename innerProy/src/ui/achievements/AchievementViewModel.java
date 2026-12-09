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
    /**
     * Represents the data record for tier.
     * @param level level (<code>AchievementLevel</code>)
     * @param name name (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param requirement requirement (<code>long</code>)
     */
    public record Tier(AchievementLevel level, String name, String description, long requirement) {}

    /**
     * Creates a new <code>AchievementViewModel</code>.
     * Updates <code>tiers</code>.
     *
     * @param name name (<code>String</code>)
     * @param category category (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param secret secret (<code>boolean</code>)
     * @param masked masked (<code>boolean</code>)
     * @param level level (<code>AchievementLevel</code>)
     * @param completed completed (<code>boolean</code>)
     * @param progress progress (<code>long</code>)
     * @param tiers tiers (<code>List&lt;Tier&gt;</code>)
     * @param icon icon (<code>BufferedImage</code>)
     * @param border border (<code>BufferedImage</code>)
     */
    public AchievementViewModel {
        tiers = List.copyOf(tiers);
    }

    /**
     * Returns the result of the from operation.
     *
     * @param achievement achievement (<code>Achievement</code>)
     * @return the resulting <code>AchievementViewModel</code> value
     */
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

    /**
     * Returns the result of the next tier operation.
     *
     * @return the resulting <code>Optional&lt;Tier&gt;</code> value
     */
    public Optional<Tier> nextTier() {
        return tiers.stream().filter(t -> t.level().isHigherThan(level)).findFirst();
    }

    /**
     * Returns the result of the current tier operation.
     *
     * @return the resulting <code>Optional&lt;Tier&gt;</code> value
     */
    public Optional<Tier> currentTier() {
        return tiers.stream().filter(t -> t.level() == level).findFirst();
    }

    /**
     * Returns the result of the progress fraction operation.
     *
     * @return the resulting <code>double</code> value
     */
    public double progressFraction() {
        if (masked) return 0;
        if (completed) return 1;
        long requirement = nextTier().map(Tier::requirement).orElse(0L);
        return requirement == 0 ? 0 : Math.min(1.0, (double) progress / requirement);
    }

    /**
     * Returns the result of the searchable text operation.
     *
     * @return the resulting <code>String</code> value
     */
    public String searchableText() {
        if (masked) return "classified achievement";
        StringBuilder text = new StringBuilder(name).append(' ').append(category).append(' ').append(description);
        for (Tier tier : tiers) text.append(' ').append(tier.name()).append(' ').append(tier.description());
        return text.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Loads the image.
     *
     * @param resource resource (<code>String</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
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

    /**
     * Represents the data record for snapshot.
     * @param entries entries (<code>List&lt;AchievementViewModel&gt;</code>)
     * @param unlockedFamilies unlocked families (<code>int</code>)
     * @param completedFamilies completed families (<code>int</code>)
     * @param unlockedMilestones unlocked milestones (<code>int</code>)
     * @param totalMilestones total milestones (<code>int</code>)
     * @param collectibleUnlocked collectible unlocked (<code>int</code>)
     * @param collectibleTotal collectible total (<code>int</code>)
     */
    public record Snapshot(List<AchievementViewModel> entries, int unlockedFamilies,
                           int completedFamilies, int unlockedMilestones, int totalMilestones,
                           int collectibleUnlocked, int collectibleTotal) {
        /**
         * Creates a new <code>Snapshot</code>.
         * Updates <code>entries</code>.
         *
         * @param entries entries (<code>List&lt;AchievementViewModel&gt;</code>)
         * @param unlockedFamilies unlocked families (<code>int</code>)
         * @param completedFamilies completed families (<code>int</code>)
         * @param unlockedMilestones unlocked milestones (<code>int</code>)
         * @param totalMilestones total milestones (<code>int</code>)
         * @param collectibleUnlocked collectible unlocked (<code>int</code>)
         * @param collectibleTotal collectible total (<code>int</code>)
         */
        public Snapshot { entries = List.copyOf(entries); }
        /**
         * Returns the result of the completion fraction operation.
         *
         * @return the resulting <code>double</code> value
         */
        public double completionFraction() {
            return totalMilestones == 0 ? 0 : (double) unlockedMilestones / totalMilestones;
        }
    }

    /** Call outside Swing EDT. One DAO query, then a catalogue-backed projection. */
    public static Snapshot load(AchievementManager manager, UUID playerId) throws Exception {
        return snapshot(manager.getCatalogue(), manager.getAchievementModels(playerId));
    }

    /**
     * Returns the result of the snapshot operation.
     *
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @param models models (<code>List&lt;Achievement&gt;</code>)
     * @return the resulting <code>Snapshot</code> value
     */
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
