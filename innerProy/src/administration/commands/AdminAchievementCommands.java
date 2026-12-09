package administration.commands;

import achievements.Achievement;
import achievements.AchievementCatalogue;
import achievements.AchievementLevel;
import achievements.AchievementManager;
import achievements.AchievementType;
import app.ApplicationContext;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Local-profile achievement operations. The terminal authorizes ROOT before invoking these. */
public final class AdminAchievementCommands {
    /** Collector stored as <code>String</code>. */
    private static final String COLLECTOR =
            AchievementType.TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED.getCode();

    /** Manager stored as <code>AchievementManager</code>. */
    private final AchievementManager manager;
    /** Player ID stored as <code>UUID</code>. */
    private final UUID playerId;

    /**
     * Creates a new <code>AdminAchievementCommands</code>.
     *
     * @param manager manager (<code>AchievementManager</code>)
     * @param playerId player ID (<code>UUID</code>)
     */
    public AdminAchievementCommands(AchievementManager manager, UUID playerId) {
        this.manager = Objects.requireNonNull(manager);
        this.playerId = Objects.requireNonNull(playerId);
    }

    /**
     * Returns the result of the for local profile operation.
     *
     * @return the resulting <code>AdminAchievementCommands</code> value
     */
    public static AdminAchievementCommands forLocalProfile() {
        ApplicationContext context = ApplicationContext.getInstance();
        return new AdminAchievementCommands(
                context.getAchievementManager(), context.getLocalPlayerId());
    }

    /**
     * Returns the result of the player ID operation.
     * Reads <code>playerId</code>.
     *
     * @return the resulting <code>UUID</code> value
     */
    public UUID playerId() {
        return playerId;
    }

    /**
     * Executes the value or state handled by this method.
     *
     * @param command command (<code>AdminCommand</code>)
     * @param arguments arguments (<code>String[]</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     * @throws Exception if the operation reports this exception
     */
    public AdminCommandResult execute(AdminCommand command, String[] arguments) throws Exception {
        Objects.requireNonNull(arguments);
        return switch (command) {
            case ACHIEVEMENTS -> {
                if (arguments.length != 0) {
                    yield AdminCommandResult.failure("USAGE: ACHIEVEMENTS\n");
                }
                yield AdminCommandResult.success(directory());
            }
            case GRANT_ACHIEVEMENT -> {
                if (arguments.length < 1 || arguments.length > 2) {
                    yield AdminCommandResult.failure(
                            "USAGE: GRANT_ACHIEVEMENT <CODE> [BRONZE|GOLD|DIAMOND|CHAMP]\n"
                                    + "Omit tier to grant the highest available level.\n");
                }
                yield grantOne(arguments);
            }
            case GRANT_ALL_ACHIEVEMENTS -> {
                if (arguments.length != 1 || !arguments[0].equalsIgnoreCase("CONFIRM")) {
                    yield AdminCommandResult.failure(
                            "THIS WILL UNLOCK EVERY ACHIEVEMENT FOR THE LOCAL PROFILE.\n"
                                    + "Includes classified achievements.\n"
                                    + "Run GRANT_ALL_ACHIEVEMENTS CONFIRM to proceed.\n");
                }
                yield grantAll();
            }
            case RESET_ACHIEVEMENTS -> {
                if (arguments.length != 1 || !arguments[0].equalsIgnoreCase("CONFIRM")) {
                    yield AdminCommandResult.failure("USAGE: RESET_ACHIEVEMENTS CONFIRM\n");
                }
                int affected = utils.JDBC.DatabaseService.getInstance().execute(db ->
                        db.executeUpdate("DELETE FROM player_achievements WHERE player_id = ?",
                                playerId.toString()));
                yield AdminCommandResult.success("Local achievement progress reset: " + affected
                        + " rows removed. Match history and award deduplication retained.");
            }
            default -> throw new IllegalArgumentException("Not an achievement command.");
        };
    }

    /**
     * Loads the value or state handled by this method.
     *
     * @return the resulting <code>List&lt;Achievement&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    private List<Achievement> load() throws Exception {
        List<Achievement> models = manager.getAchievementModels(playerId);
        if (models.size() != manager.getCatalogue().getFamilyCount()) {
            throw new IllegalStateException("Local profile or achievement catalogue is incomplete.");
        }
        return models;
    }

    /**
     * Returns the result of the directory operation.
     *
     * @return the resulting <code>String</code> value
     * @throws Exception if the operation reports this exception
     */
    private String directory() throws Exception {
        StringBuilder out = new StringBuilder("\n=== CLASSIFIED ACHIEVEMENT DIRECTORY ===\n")
                .append("LOCAL PROFILE: ").append(playerId).append("\n\n");
        List<Achievement> models = load();
        for (Achievement achievement : models) {
            out.append(achievement.getCode()).append(" | ")
                    .append(achievement.getLevel()).append(" / ")
                    .append(achievement.getHighestLevel());
            if (achievement.isHidden()) out.append(" [CLASSIFIED]");
            if (achievement.getCode().equals(COLLECTOR)) out.append(" [DERIVED]");
            out.append('\n');
        }
        return out.append('\n').append(summary(models)).append('\n').toString();
    }

    /**
     * Grants the one.
     *
     * @param arguments arguments (<code>String[]</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     * @throws Exception if the operation reports this exception
     */
    private AdminCommandResult grantOne(String[] arguments) throws Exception {
        String code = arguments[0].toUpperCase(Locale.ROOT);
        AchievementCatalogue.Entry entry = manager.getCatalogue().find(code).orElse(null);
        if (entry == null) {
            return AdminCommandResult.failure("UNKNOWN ACHIEVEMENT CODE. Type ACHIEVEMENTS.\n");
        }
        if (code.equals(COLLECTOR)) {
            return AdminCommandResult.failure("The collector is derived from other unlocked milestones.\n"
                    + "Grant other achievements or use GRANT_ALL_ACHIEVEMENTS CONFIRM.\n");
        }
        AchievementLevel level = entry.getHighestLevel();
        if (arguments.length == 2) {
            try {
                level = AchievementLevel.valueOf(arguments[1].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return AdminCommandResult.failure("INVALID TIER. Use BRONZE, GOLD, DIAMOND or CHAMP.\n");
            }
        }
        if (level == AchievementLevel.LOCKED || entry.getTier(level).isEmpty()) {
            return AdminCommandResult.failure("UNSUPPORTED TIER FOR " + code + ".\n");
        }
        Achievement before = manager.getAchievementModel(playerId, code).orElseThrow();
        grant(before, level);
        synchronizeCollector();
        Achievement after = manager.getAchievementModel(playerId, code).orElseThrow();
        return AdminCommandResult.success("\n=== ACHIEVEMENT GRANT ===\n"
                + "PROFILE: " + playerId + "\n"
                + "ACHIEVEMENT: " + after.getName() + " (" + code + ")\n"
                + "TIER: " + before.getLevel() + " -> " + after.getLevel() + "\n"
                + "PROGRESS: " + after.getProgress() + "\n"
                + (before.getLevel() == after.getLevel() ? "Already at or above requested tier.\n" : "Grant persisted.\n")
                + "Match statistics unchanged.\n");
    }

    /**
     * Grants the value or state handled by this method.
     *
     * @param before before (<code>Achievement</code>)
     * @param level level (<code>AchievementLevel</code>)
     * @throws Exception if the operation reports this exception
     */
    private void grant(Achievement before, AchievementLevel level) throws Exception {
        long requirement = before.getDefinition().getTier(level).orElseThrow().requirement();
        // Existing DAO uses MAX for absolute progress and never downgrades a tier.
        if (!before.getLevel().isAtLeast(level) || before.getProgress() < requirement) {
            manager.updateAchievement(playerId, before.getCode(),
                    Math.max(before.getProgress(), requirement));
        }
    }

    /**
     * Performs the synchronize collector operation.
     *
     * @throws Exception if the operation reports this exception
     */
    private void synchronizeCollector() throws Exception {
        long progress = manager.calculateCollectorProgress(playerId);
        manager.updateAchievement(playerId, COLLECTOR, progress);
    }

    /**
     * Grants the all.
     *
     * @return the resulting <code>AdminCommandResult</code> value
     * @throws Exception if the operation reports this exception
     */
    private AdminCommandResult grantAll() throws Exception {
        List<Achievement> before = load();
        int prior = before.stream().mapToInt(Achievement::getUnlockedMilestones).sum();
        // Do not create fake wins, matches, or career-history records. The collector
        // is recalculated from other achievements after they have all been granted.
        for (Achievement achievement : before) {
            if (!achievement.getCode().equals(COLLECTOR)) {
                grant(achievement, achievement.getHighestLevel());
            }
        }
        synchronizeCollector();
        List<Achievement> after = load();
        int now = after.stream().mapToInt(Achievement::getUnlockedMilestones).sum();
        if (after.stream().anyMatch(a -> !a.isCompleted())) {
            throw new IllegalStateException("Not all tiers reached mastery. Inspect the directory and retry.");
        }
        return AdminCommandResult.success("\n=== FULL CATALOGUE GRANT ===\n"
                + "PROFILE: " + playerId + "\n" + summary(after) + "\n"
                + "NEW MILESTONES: " + (now - prior) + "\n"
                + "All public and classified achievements unlocked.\n"
                + "Match statistics unchanged.\n");
    }

    /**
     * Returns the result of the summary operation.
     *
     * @param models models (<code>List&lt;Achievement&gt;</code>)
     * @return the resulting <code>String</code> value
     * @throws Exception if the operation reports this exception
     */
    private String summary(List<Achievement> models) throws Exception {
        long mastered = models.stream().filter(Achievement::isCompleted).count();
        int milestones = models.stream().mapToInt(Achievement::getUnlockedMilestones).sum();
        return "FAMILIES MASTERED: " + mastered + " / " + manager.getCatalogue().getFamilyCount()
                + "\nMILESTONES: " + milestones + " / " + manager.getCatalogue().getMilestoneCount();
    }
}
