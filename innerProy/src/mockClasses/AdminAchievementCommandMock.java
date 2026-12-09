package mockClasses;

import achievements.Achievement;
import achievements.AchievementLevel;
import achievements.AchievementManager;
import achievements.AchievementType;
import administration.AdminAuditLog;
import administration.AdminIdentity;
import administration.AdminService;
import administration.authentication.AdminAuthenticator;
import administration.commands.AdminAchievementCommands;
import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;
import administration.permission.AdminPermission;
import administration.permission.AdminRole;
import administration.permission.PermissionManager;
import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.PlayerDAO;
import utils.JDBC.DAO.StatisticsDAO;

import java.util.Arrays;
import java.util.UUID;

/**
 * Represents the admin achievement command mock.
 */
public final class AdminAchievementCommandMock {
    /**
     * Entry point for <code>AdminAchievementCommandMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {
        System.out.println("=== ADMIN ACHIEVEMENT COMMAND TEST ===");
        DatabaseService database = DatabaseService.getInstance();
        AdminAuthenticator authenticator = new AdminAuthenticator();
        AdminService service = new AdminService(authenticator,
                new PermissionManager(), new AdminAuditLog());
        char[] password = "Test-Only-Achievement-Password".toCharArray();
        try {
            database.initialize();
            AchievementManager achievements = new AchievementManager(database);
            achievements.initializeAchievements();
            UUID player = UUID.randomUUID();
            UUID other = UUID.randomUUID();
            PlayerDAO players = new PlayerDAO(database);
            players.createPlayer(player, "Admin Achievement Test");
            players.createPlayer(other, "Other Profile");
            StatisticsDAO statistics = new StatisticsDAO(database);
            var before = statistics.getOrCreateStatistics(player);

            AdminCommandManager commands = new AdminCommandManager(service,
                    () -> new AdminAchievementCommands(achievements, player));
            AdminCommandContext root = login(authenticator, service, "000", AdminRole.ROOT, password);
            AdminCommandContext architect = login(authenticator, service, "001", AdminRole.ARCHITECT, password);
            AdminCommandContext moderator = login(authenticator, service, "MOD_001", AdminRole.MODERATOR, password);

            check(!commands.execute("GRANT_ALL_ACHIEVEMENTS CONFIRM", null).success(), "Unauthenticated grant rejected");
            check(!commands.execute("GRANT_ACHIEVEMENT WIN_GAMES GOLD", moderator).success(), "Moderator grant rejected");
            check(!commands.execute("GRANT_ALL_ACHIEVEMENTS CONFIRM", architect).success(), "Architect grant rejected");
            check(!commands.execute("ACHIEVEMENTS", architect).success(), "Classified directory restricted");
            check(!commands.execute("HELP", moderator).output().contains("GRANT_ACHIEVEMENT"), "Non-root HELP conceals grant");
            check(commands.getMatchingCommands("GRANT", root).size() == 2, "Root autocomplete lists both grant commands");
            check(commands.execute("ACHIEVEMENTS", root).output().contains("WIN_GAMES"), "Root directory lists codes");
            check(!commands.execute("GRANT_ALL_ACHIEVEMENTS", root).success(), "Bulk confirmation required");
            check(!commands.execute("GRANT_ACHIEVEMENT DOES_NOT_EXIST", root).success(), "Unknown code rejected");
            check(!commands.execute("GRANT_ACHIEVEMENT WIN_GAMES LOCKED", root).success(), "LOCKED grant rejected");
            check(!commands.execute("GRANT_ACHIEVEMENT LUCK_OF_THE_GODS BRONZE", root).success(), "Unsupported unique tier rejected");
            check(model(achievements, player, "WIN_GAMES").getLevel() == AchievementLevel.LOCKED, "Rejected commands made no progress");

            check(commands.execute("grant_achievement win_games gold", root).success(), "Grant individual tier");
            check(model(achievements, player, "WIN_GAMES").getLevel() == AchievementLevel.GOLD, "Gold persisted");
            long progress = model(achievements, player, "WIN_GAMES").getProgress();
            check(commands.execute("GRANT_ACHIEVEMENT WIN_GAMES BRONZE", root).success(), "Lower grant is safe");
            check(model(achievements, player, "WIN_GAMES").getProgress() == progress
                    && model(achievements, player, "WIN_GAMES").getLevel() == AchievementLevel.GOLD, "No tier or progress downgrade");
            achievements.synchronizeStatistics(player);
            check(model(achievements, player, "WIN_GAMES").getLevel() == AchievementLevel.GOLD, "Real statistics synchronization preserves grant");
            check(commands.execute("GRANT_ACHIEVEMENT LUCK_OF_THE_GODS", root).success(), "Single-tier secret grant");
            check(model(achievements, player, "LUCK_OF_THE_GODS").isCompleted(), "Secret revealed at its actual highest tier");

            var all = commands.execute("GRANT_ALL_ACHIEVEMENTS CONFIRM", root);
            check(all.success(), "All catalogue grants succeeded: " + all.output());
            var models = achievements.getAchievementModels(player);
            check(models.size() == 44 && models.stream().allMatch(Achievement::isCompleted), "All 44 families mastered");
            check(models.stream().mapToInt(Achievement::getUnlockedMilestones).sum() == 164, "All 164 milestones unlocked");
            check(achievements.calculateCollectorProgress(player) == 160, "Collector counts 160 other milestones");
            check(model(achievements, player, AchievementType.TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED.getCode()).isCompleted(), "Collector mastered");
            check(commands.execute("GRANT_ALL_ACHIEVEMENTS CONFIRM", root).output().contains("NEW MILESTONES: 0"), "Bulk grant idempotent");
            check(statistics.getOrCreateStatistics(player).equals(before), "Actual game statistics unchanged");
            check(achievements.getAchievementModels(other).stream().noneMatch(Achievement::isUnlocked), "Other profile unaffected");
            check(service.getAuditEntries(root.token(), root.contextId()).stream().anyMatch(e -> e.permission() == AdminPermission.GRANT_ACHIEVEMENTS), "Authorization audited");
            service.logout(root.token(), root.contextId());
            check(!commands.execute("GRANT_ACHIEVEMENT WIN_GAMES", root).success(), "Revoked session rejected");
            System.out.println("ALL ADMIN ACHIEVEMENT COMMAND TESTS PASSED");
        } finally {
            Arrays.fill(password, '\0');
            service.shutdown();
            database.shutdown();
        }
    }

    /**
     * Returns the result of the login operation.
     *
     * @param authenticator authenticator (<code>AdminAuthenticator</code>)
     * @param service service (<code>AdminService</code>)
     * @param account account (<code>String</code>)
     * @param role role (<code>AdminRole</code>)
     * @param password password (<code>char[]</code>)
     * @return the resulting <code>AdminCommandContext</code> value
     */
    private static AdminCommandContext login(AdminAuthenticator authenticator, AdminService service,
                                              String account, AdminRole role, char[] password) {
        authenticator.registerAccount(new AdminIdentity(account, "Test " + account, role, true), password);
        UUID context = service.openContext();
        return AdminCommandContext.fromSession(service.login(account, password, context).orElseThrow());
    }

    /**
     * Returns the result of the model operation.
     *
     * @param manager manager (<code>AchievementManager</code>)
     * @param player player (<code>UUID</code>)
     * @param code code (<code>String</code>)
     * @return the resulting <code>Achievement</code> value
     * @throws Exception if the operation reports this exception
     */
    private static Achievement model(AchievementManager manager, UUID player, String code) throws Exception {
        return manager.getAchievementModel(player, code).orElseThrow();
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("[FAIL] " + message);
        System.out.println("[PASS] " + message);
    }
}
