
package app;

import achievements.AchievementManager;

import EasterEgg.Lore.LoreManager;

import game.profile.PlayerIdentityManager;
import game.profile.PlayerProfileService;

import game.settings.SettingsService;
import game.statistics.PlayerStatisticsService;
import game.statistics.LegacyStatisticsMigrator;

import model.PlayerProfile;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.MatchDAO;
import utils.JDBC.DAO.LoreDAO;

import java.util.UUID;

import administration.AdminService;
import java.util.Optional;

import achievements.AchievementService;
import achievements.AchievementRecoveryService;
import achievements.PendingAchievementStore;
import utils.JDBC.DatabaseConfig;

/**
 * Represents the application context.
 * Implements <code>AutoCloseable</code>.
 */
public final class ApplicationContext
        implements AutoCloseable {

    // =====================================================
    // SINGLETON
    // =====================================================

    /** Instance stored as <code>ApplicationContext</code>. */
    private static final ApplicationContext INSTANCE =
            new ApplicationContext();

    // =====================================================
    // SERVICES
    // =====================================================

    /** Database stored as <code>DatabaseService</code>. */
    private final DatabaseService database;

    /** Profile service stored as <code>PlayerProfileService</code>. */
    private final PlayerProfileService profileService;

    /** Statistics service stored as <code>PlayerStatisticsService</code>. */
    private final PlayerStatisticsService statisticsService;

    /** Lore DAO stored as <code>LoreDAO</code>. */
    private final LoreDAO loreDAO;

    /** Lore manager stored as <code>LoreManager</code>. */
    private LoreManager loreManager;

    /** Achievement service stored as <code>AchievementService</code>. */
    private final AchievementService achievementService;

    /** Achievement recovery service stored as <code>AchievementRecoveryService</code>. */
    private final AchievementRecoveryService achievementRecoveryService;

    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized;

    /** Admin service stored as <code>AdminService</code>. */
    private AdminService adminService;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>ApplicationContext</code>.
     */
    private ApplicationContext() {

        this.database =
                DatabaseService.getInstance();

        this.loreDAO =
                new LoreDAO(database);

        this.profileService =
                new PlayerProfileService(
                        database,
                        new PlayerIdentityManager()
                );

        this.statisticsService =
                new PlayerStatisticsService(database);

        this.achievementService =
                new AchievementService(database);

        this.achievementRecoveryService = new AchievementRecoveryService(
                PendingAchievementStore.forDatabase(DatabaseConfig.getInstance()),
                achievementService
        );
    }

    /**
     * Returns the instance.
     * Reads <code>INSTANCE</code>.
     *
     * @return the instance
     */
    public static ApplicationContext getInstance() {

        return INSTANCE;
    }

    // =====================================================
    // INITIALIZE APPLICATION
    // =====================================================

    /**
     * Initializes the value or state handled by this method.
     * Delegates to <code>initialize</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @throws Exception if the operation reports this exception
     */
    public synchronized void initialize() throws Exception {

        initialize(null);
    }

    /**
     * Initializes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param localAdminService local admin service (<code>AdminService</code>)
     * @throws Exception if the operation reports this exception
     */
    public synchronized void initialize(
            AdminService localAdminService
    ) throws Exception {

        if (initialized) {
            return;
        }

        // Continue with the existing initialization code.
        try {

            // INITIALIZE DATABASE

            database.initialize();

            // INITIALIZE LOCAL PLAYER

            profileService.initialize("Player");

            // INITIALIZE STATISTICS

            statisticsService.initialize();

            UUID playerId =
                    profileService.getLocalPlayerId();

            // MIGRATE LEGACY STATISTICS

            LegacyStatisticsMigrator migrator =
                    new LegacyStatisticsMigrator(database);

            migrator.migrate(playerId);

            // Recover durable match receipts after catalogue and profile initialization.
            // A failed replay remains on disk and does not prevent menu startup.
            AchievementRecoveryService.logReport(
                    achievementRecoveryService.recover(playerId)
            );

            // RESTORE NARRATIVE PROGRESS

            loreManager = LoreManager.restore(

                    loreDAO.loadDiscoveries(playerId),

                    discovery -> loreDAO.saveDiscovery(
                            playerId,
                            discovery
                    )
            );

            // APPLICATION READY

            initialized = true;
            this.adminService = localAdminService;
            achievementRecoveryService.start(playerId);

        } catch (Exception e) {

            achievementRecoveryService.close();

            if (localAdminService != null) {
                localAdminService.shutdown();
            }

            adminService = null;

            initialized = false;

            loreManager = null;

            database.shutdown();

            throw e;
        }
    }

    // =====================================================
    // DATABASE
    // =====================================================

    /**
     * Returns the database.
     * Execution is synchronized on the method's monitor.
     *
     * @return the database
     */
    public synchronized DatabaseService getDatabase() {

        requireInitialized();

        return database;
    }

    /**
     * Returns the admin service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the admin service
     */
    public synchronized Optional<AdminService> getAdminService() {

        requireInitialized();

        return Optional.ofNullable(adminService);
    }

    // =====================================================
    // LORE SYSTEM
    // =====================================================

    /**
     * Returns the lore manager.
     * Execution is synchronized on the method's monitor.
     *
     * @return the lore manager
     */
    public synchronized LoreManager getLoreManager() {

        requireInitialized();

        return loreManager;
    }

    /**
     * Returns the lore DAO.
     * Execution is synchronized on the method's monitor.
     *
     * @return the lore DAO
     */
    public synchronized LoreDAO getLoreDAO() {

        requireInitialized();

        return loreDAO;
    }

    // =====================================================
    // PROFILE SERVICE
    // =====================================================

    /**
     * Returns the profile service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the profile service
     */
    public synchronized PlayerProfileService
    getProfileService() {

        requireInitialized();

        return profileService;
    }

    // =====================================================
    // LOCAL PLAYER
    // =====================================================

    /**
     * Returns the local profile.
     * Execution is synchronized on the method's monitor.
     *
     * @return the local profile
     * @throws Exception if the operation reports this exception
     */
    public synchronized PlayerProfile getLocalProfile()
            throws Exception {

        requireInitialized();

        return profileService.getProfile();
    }

    /**
     * Returns the local player ID.
     * Execution is synchronized on the method's monitor.
     *
     * @return the local player ID
     */
    public synchronized UUID getLocalPlayerId() {

        requireInitialized();

        return profileService.getLocalPlayerId();
    }

    // =====================================================
    // STATISTICS SERVICE
    // =====================================================

    /**
     * Returns the statistics service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the statistics service
     */
    public synchronized PlayerStatisticsService
    getStatisticsService() {

        requireInitialized();

        return statisticsService;
    }

    // =====================================================
    // ACHIEVEMENT MANAGER
    // =====================================================

    /**
     * Returns the achievement manager.
     * Execution is synchronized on the method's monitor.
     *
     * @return the achievement manager
     */
    public synchronized AchievementManager
    getAchievementManager() {

        requireInitialized();

        return statisticsService.getAchievementManager();
    }

    // =====================================================
    // SETTINGS SERVICE
    // =====================================================

    /**
     * Returns the settings service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the settings service
     */
    public synchronized SettingsService
    getSettingsService() {

        requireInitialized();

        return profileService.getSettingsService();
    }

    // =====================================================
    // MATCH DAO
    // =====================================================

    /**
     * Returns the match DAO.
     * Execution is synchronized on the method's monitor.
     *
     * @return the match DAO
     */
    public synchronized MatchDAO getMatchDAO() {

        requireInitialized();

        return statisticsService.getMatchDAO();
    }

    // =====================================================
    // APPLICATION STATE
    // =====================================================

    /**
     * Reports whether initialized applies.
     * Reads <code>initialized</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether initialized applies
     */
    public synchronized boolean isInitialized() {

        return initialized;
    }

    /**
     * Performs the require initialized operation.
     */
    private void requireInitialized() {

        if (!initialized) {

            throw new IllegalStateException(
                    "Application context "
                            + "has not been initialized."
            );
        }
    }
    /**
     * Returns the achievement service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the achievement service
     */
    public synchronized AchievementService
    getAchievementService() {

        requireInitialized();

        return achievementService;
    }


    // =====================================================
    // SHUTDOWN
    // =====================================================

    /**
     * Returns the achievement recovery service.
     * Execution is synchronized on the method's monitor.
     *
     * @return the achievement recovery service
     */
    public synchronized AchievementRecoveryService getAchievementRecoveryService() {
        requireInitialized();
        return achievementRecoveryService;
    }

    /**
     * Performs the shutdown operation.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void shutdown() {

        initialized = false;
        achievementRecoveryService.close();

        if (adminService != null) {

            adminService.shutdown();

            adminService = null;
        }

        loreManager = null;

        database.shutdown();
    }

    /**
     * Closes the resources managed by this object.
     * Delegates to <code>shutdown</code>.
     */
    @Override
    public void close() {

        shutdown();
    }
}
