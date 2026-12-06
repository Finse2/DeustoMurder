package achievements;

import utils.JDBC.DAO.AchievementDAO;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

//lmao init commit

public final class Achievement {

    private final UUID playerId;

    private final AchievementCatalogue.Entry definition;

    private final long progress;

    private final AchievementLevel level;

    private final Long unlockedAt;

    private final Long updatedAt;

    // ==============================
    // CONSTRUCTOR
    // ==============================

    public Achievement(
            UUID playerId,
            AchievementCatalogue.Entry definition,
            long progress,
            AchievementLevel level,
            Long unlockedAt,
            Long updatedAt
    ) {

        this.playerId = Objects.requireNonNull(playerId);
        this.definition = Objects.requireNonNull(definition);
        this.level = Objects.requireNonNull(level);

        if (progress < 0) {
            throw new IllegalArgumentException(
                    "Achievement progress cannot be negative."
            );
        }

        if (level != AchievementLevel.LOCKED
                && definition.getTier(level).isEmpty()) {

            throw new IllegalArgumentException(
                    "Unsupported achievement level: " + level
            );
        }

        this.progress = progress;
        this.unlockedAt = unlockedAt;
        this.updatedAt = updatedAt;
    }

    // ==============================
    // DATABASE CONVERSION
    // ==============================

    public static Achievement fromProgress(
            AchievementDAO.AchievementProgress progress,
            AchievementCatalogue catalogue
    ) {

        return new Achievement(

                progress.playerId(),

                catalogue.require(
                        progress.definition().code()
                ),

                progress.progress(),

                AchievementLevel.valueOf(
                        progress.level()
                ),

                progress.unlockedAt(),

                progress.updatedAt()
        );
    }

    // ==============================
    // IDENTITY
    // ==============================

    public UUID getPlayerId() {
        return playerId;
    }

    public String getCode() {
        return definition.code();
    }

    public String getCatalogueId() {
        return definition.catalogueId();
    }

    public AchievementCatalogue.Entry getDefinition() {
        return definition;
    }

    public String getCategory() {
        return definition.category();
    }

    public String getName() {
        return definition.name();
    }

    public String getDescription() {
        return definition.description();
    }

    // ==============================
    // ACHIEVEMENT STATE
    // ==============================

    public long getProgress() {
        return progress;
    }

    public AchievementLevel getLevel() {
        return level;
    }

    public AchievementLevel getHighestLevel() {
        return definition.getHighestLevel();
    }

    public boolean isHidden() {
        return definition.hidden();
    }

    public boolean isUnlocked() {
        return level.isUnlocked();
    }

    public boolean isCompleted() {
        return level == getHighestLevel();
    }

    public boolean isVisible() {
        return !isHidden() || isUnlocked();
    }

    public boolean isSingleLevel() {
        return definition.isSingleLevel();
    }

    // ==============================
    // CURRENT TIER
    // ==============================

    public Optional<AchievementCatalogue.Tier> getCurrentTier() {
        return definition.getTier(level);
    }

    public String getCurrentTierName() {

        return getCurrentTier()
                .map(AchievementCatalogue.Tier::name)
                .orElse("Locked");
    }

    public String getCurrentTierDescription() {

        return getCurrentTier()
                .map(AchievementCatalogue.Tier::description)
                .orElse(definition.description());
    }

    // ==============================
    // NEXT TIER
    // ==============================

    public Optional<AchievementCatalogue.Tier> getNextTier() {

        return definition.tiers()
                .stream()
                .filter(tier ->
                        tier.level().isHigherThan(level)
                )
                .findFirst();
    }

    public Optional<AchievementLevel> getNextLevel() {

        return getNextTier()
                .map(AchievementCatalogue.Tier::level);
    }

    public Optional<Long> getNextRequirement() {

        return getNextTier()
                .map(AchievementCatalogue.Tier::requirement);
    }

    public long getRemainingProgress() {

        return getNextRequirement()
                .map(requirement ->
                        Math.max(0L, requirement - progress)
                )
                .orElse(0L);
    }

    // ==============================
    // PROGRESSION
    // ==============================

    public int getUnlockedMilestones() {

        return (int) definition.tiers()
                .stream()
                .filter(tier ->
                        level.isAtLeast(tier.level())
                )
                .count();
    }

    public int getTotalMilestones() {
        return definition.tiers().size();
    }

    public double getProgressPercentage() {

        if (isCompleted()) {
            return 100.0;
        }

        long nextRequirement =
                getNextRequirement().orElseThrow();

        return Math.min(
                100.0,
                100.0 * progress / nextRequirement
        );
    }

    public double getTierProgressPercentage() {

        if (isCompleted()) {
            return 100.0;
        }

        long currentRequirement = getCurrentTier()
                .map(AchievementCatalogue.Tier::requirement)
                .orElse(0L);

        long nextRequirement =
                getNextRequirement().orElseThrow();

        long interval =
                nextRequirement - currentRequirement;

        long relativeProgress =
                Math.max(0L, progress - currentRequirement);

        return Math.min(
                100.0,
                100.0 * relativeProgress / interval
        );
    }

    public double getMasteryPercentage() {

        return 100.0
                * getUnlockedMilestones()
                / getTotalMilestones();
    }

    // ==============================
    // TIMESTAMPS
    // ==============================

    public Optional<Instant> getUnlockedAt() {

        return Optional.ofNullable(unlockedAt)
                .map(Instant::ofEpochMilli);
    }

    public Optional<Instant> getUpdatedAt() {

        return Optional.ofNullable(updatedAt)
                .map(Instant::ofEpochMilli);
    }

    // ==============================
    // VISUAL ASSETS
    // ==============================

    public Optional<String> getIconPath() {

        return Optional.ofNullable(
                definition.iconPath()
        );
    }

    public Optional<String> getBorderPath() {

        String base =
                "ressources/Achievements_Images/borders/";

        return switch (level) {

            case LOCKED -> Optional.empty();

            case BRONZE -> Optional.of(
                    base + "BRONCE_STAGE_1.png"
            );

            case GOLD -> Optional.of(
                    base + "ORO_STAGE_2.png"
            );

            case DIAMOND -> Optional.of(
                    base + "DIAMANTE_STAGE_3.png"
            );

            case CHAMP -> Optional.of(
                    base + "CAMPEON_STAGE_4.png"
            );
        };
    }

    // ==============================
    // DEBUGGING
    // ==============================

    @Override
    public String toString() {

        return "Achievement{" +
                "playerId=" + playerId +
                ", code='" + getCode() + '\'' +
                ", level=" + level +
                ", progress=" + progress +
                ", completed=" + isCompleted() +
                '}';
    }
}