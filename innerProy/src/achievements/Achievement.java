package achievements;

import utils.JDBC.DAO.AchievementDAO;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;



/**
 * Represents the achievement.
 */
public final class Achievement {

    /** Player ID stored as <code>UUID</code>. */
    private final UUID playerId;

    /** Definition stored as <code>AchievementCatalogue.Entry</code>. */
    private final AchievementCatalogue.Entry definition;

    /** Progress stored as <code>long</code>. */
    private final long progress;

    /** Level stored as <code>AchievementLevel</code>. */
    private final AchievementLevel level;

    /** Unlocked at stored as <code>Long</code>. */
    private final Long unlockedAt;

    /** Updated at stored as <code>Long</code>. */
    private final Long updatedAt;

    // CONSTRUCTOR

    /**
     * Creates a new <code>Achievement</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param definition definition (<code>AchievementCatalogue.Entry</code>)
     * @param progress progress (<code>long</code>)
     * @param level level (<code>AchievementLevel</code>)
     * @param unlockedAt unlocked at (<code>Long</code>)
     * @param updatedAt updated at (<code>Long</code>)
     */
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
            throw new IllegalArgumentException("Achievement progress cannot be negative.");
        }

        if (level != AchievementLevel.LOCKED && definition.getTier(level).isEmpty()) {

            throw new IllegalArgumentException("Unsupported achievement level: " + level);
        }
        this.progress = progress;
        this.unlockedAt = unlockedAt;
        this.updatedAt = updatedAt;
    }

    // DATABASE CONVERSION


    /**
     * Creates a value from progress.
     *
     * @param progress progress (<code>AchievementDAO.AchievementProgress</code>)
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @return the resulting <code>Achievement</code> value
     */
    public static Achievement fromProgress(
            AchievementDAO.AchievementProgress progress,
            AchievementCatalogue catalogue
    ) {
        return new Achievement(
                progress.playerId(),
                catalogue.require(progress.definition().code()),
                progress.progress(),
                AchievementLevel.valueOf(progress.level()),
                progress.unlockedAt(),
                progress.updatedAt()
        );
    }


    // IDENTITY


    /**
     * Returns the player ID.
     * Reads <code>playerId</code>.
     *
     * @return the player ID
     */
    public UUID getPlayerId() {
        return playerId;
    }

    /**
     * Returns the code.
     * Delegates to <code>definition.code</code>.
     *
     * @return the code
     */
    public String getCode() {
        return definition.code();
    }

    /**
     * Returns the catalogue ID.
     * Delegates to <code>definition.catalogueId</code>.
     *
     * @return the catalogue ID
     */
    public String getCatalogueId() {
        return definition.catalogueId();
    }

    /**
     * Returns the definition.
     * Reads <code>definition</code>.
     *
     * @return the definition
     */
    public AchievementCatalogue.Entry getDefinition() {
        return definition;
    }

    /**
     * Returns the category.
     * Delegates to <code>definition.category</code>.
     *
     * @return the category
     */
    public String getCategory() {
        return definition.category();
    }

    /**
     * Returns the name.
     * Delegates to <code>definition.name</code>.
     *
     * @return the name
     */
    public String getName() {
        return definition.name();
    }

    /**
     * Returns the description.
     * Delegates to <code>definition.description</code>.
     *
     * @return the description
     */
    public String getDescription() {
        return definition.description();
    }


    // ACHIEVEMENT STATE


    /**
     * Returns the progress.
     * Reads <code>progress</code>.
     *
     * @return the progress
     */
    public long getProgress() {
        return progress;
    }

    /**
     * Returns the level.
     * Reads <code>level</code>.
     *
     * @return the level
     */
    public AchievementLevel getLevel() {
        return level;
    }

    /**
     * Returns the highest level.
     * Delegates to <code>definition.getHighestLevel</code>.
     *
     * @return the highest level
     */
    public AchievementLevel getHighestLevel() {
        return definition.getHighestLevel();
    }

    /**
     * Reports whether hidden applies.
     * Delegates to <code>definition.hidden</code>.
     *
     * @return whether hidden applies
     */
    public boolean isHidden() {
        return definition.hidden();
    }

    /**
     * Reports whether unlocked applies.
     * Delegates to <code>level.isUnlocked</code>.
     *
     * @return whether unlocked applies
     */
    public boolean isUnlocked() {
        return level.isUnlocked();
    }

    /**
     * Reports whether completed applies.
     *
     * @return whether completed applies
     */
    public boolean isCompleted() {
        return level == getHighestLevel();
    }

    /**
     * Reports whether visible applies.
     *
     * @return whether visible applies
     */
    public boolean isVisible() {
        return !isHidden() || isUnlocked();
    }

    /**
     * Reports whether single level applies.
     * Delegates to <code>definition.isSingleLevel</code>.
     *
     * @return whether single level applies
     */
    public boolean isSingleLevel() {
        return definition.isSingleLevel();
    }


    // CURRENT TIER


    /**
     * Returns the current tier.
     * Delegates to <code>definition.getTier</code>.
     *
     * @return the current tier
     */
    public Optional<AchievementCatalogue.Tier> getCurrentTier() {
        return definition.getTier(level);
    }

    /**
     * Returns the current tier name.
     *
     * @return the current tier name
     */
    public String getCurrentTierName() {

        return getCurrentTier()
                .map(AchievementCatalogue.Tier::name)
                .orElse("Locked");
    }

    /**
     * Returns the current tier description.
     *
     * @return the current tier description
     */
    public String getCurrentTierDescription() {

        return getCurrentTier()
                .map(AchievementCatalogue.Tier::description)
                .orElse(definition.description());
    }


    // NEXT TIER


    /**
     * Returns the next tier.
     *
     * @return the next tier
     */
    public Optional<AchievementCatalogue.Tier> getNextTier() {
        return definition.tiers()
                .stream()
                .filter(tier -> tier.level().isHigherThan(level))
                .findFirst();
    }

    /**
     * Returns the next level.
     *
     * @return the next level
     */
    public Optional<AchievementLevel> getNextLevel() {

        return getNextTier()
                .map(AchievementCatalogue.Tier::level);
    }

    /**
     * Returns the next requirement.
     *
     * @return the next requirement
     */
    public Optional<Long> getNextRequirement() {
        return getNextTier().map(AchievementCatalogue.Tier::requirement);
    }

    /**
     * Returns the remaining progress.
     *
     * @return the remaining progress
     */
    public long getRemainingProgress() {
        return getNextRequirement()
                .map(requirement -> Math.max(0L, requirement - progress))
                .orElse(0L);
    }


    // PROGRESSION


    /**
     * Returns the unlocked milestones.
     *
     * @return the unlocked milestones
     */
    public int getUnlockedMilestones() {

        return (int) definition.tiers()
                .stream()
                .filter(tier -> level.isAtLeast(tier.level()))
                .count();
    }

    /**
     * Returns the total milestones.
     *
     * @return the total milestones
     */
    public int getTotalMilestones() {
        return definition.tiers().size();
    }

    /**
     * Returns the progress percentage.
     *
     * @return the progress percentage
     */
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

    /**
     * Returns the tier progress percentage.
     *
     * @return the tier progress percentage
     */
    public double getTierProgressPercentage() {

        if (isCompleted()) {
            return 100.0;
        }

        long currentRequirement = getCurrentTier()
                .map(AchievementCatalogue.Tier::requirement)
                .orElse(0L);

        long nextRequirement = getNextRequirement().orElseThrow();

        long interval = nextRequirement - currentRequirement;

        long relativeProgress = Math.max(0L, progress - currentRequirement);

        return Math.min(
                100.0,
                100.0 * relativeProgress / interval
        );
    }

    /**
     * Returns the mastery percentage.
     *
     * @return the mastery percentage
     */
    public double getMasteryPercentage() {

        return 100.0
                * getUnlockedMilestones()
                / getTotalMilestones();
    }


    // TIMESTAMPS


    /**
     * Returns the unlocked at.
     *
     * @return the unlocked at
     */
    public Optional<Instant> getUnlockedAt() {
        return Optional.ofNullable(unlockedAt).map(Instant::ofEpochMilli);
    }

    /**
     * Returns the updated at.
     *
     * @return the updated at
     */
    public Optional<Instant> getUpdatedAt() {
        return Optional.ofNullable(updatedAt).map(Instant::ofEpochMilli);
    }


    // VISUAL ASSETS

    /**
     * Returns the icon path.
     * Delegates to <code>Optional.ofNullable</code>.
     *
     * @return the icon path
     */
    public Optional<String> getIconPath() {

        return Optional.ofNullable(
                definition.iconPath()
        );
    }

    /**
     * Returns the border path.
     *
     * @return the border path
     */
    public Optional<String> getBorderPath() {

        String base = "ressources/Achievements_Images/borders/";

        return switch (level) {
            case LOCKED -> Optional.empty();
            case BRONZE -> Optional.of(base + "BRONCE_STAGE_1.png");
            case GOLD -> Optional.of(base + "ORO_STAGE_2.png");
            case DIAMOND -> Optional.of(base + "DIAMANTE_STAGE_3.png");
            case CHAMP -> Optional.of(base + "CAMPEON_STAGE_4.png");
        };
    }

    // DEBUGGING

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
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