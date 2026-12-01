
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

public final class ApplicationContext
        implements AutoCloseable {

    // =====================================================
    // SINGLETON
    // =====================================================

    private static final ApplicationContext INSTANCE =
            new ApplicationContext();

    // =====================================================
    // SERVICES
    // =====================================================

    private final DatabaseService database;

    private final PlayerProfileService profileService;

    private final PlayerStatisticsService statisticsService;

    private final LoreDAO loreDAO;

    private LoreManager loreManager;

    private boolean initialized;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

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
    }

    public static ApplicationContext getInstance() {

        return INSTANCE;
    }

    // =====================================================
    // INITIALIZE APPLICATION
    // =====================================================

    public synchronized void initialize()
            throws Exception {

        if (initialized) {

            return;
        }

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

        } catch (Exception e) {

            initialized = false;

            loreManager = null;

            database.shutdown();

            throw e;
        }
    }

    // =====================================================
    // DATABASE
    // =====================================================

    public synchronized DatabaseService getDatabase() {

        requireInitialized();

        return database;
    }

    // =====================================================
    // LORE SYSTEM
    // =====================================================

    public synchronized LoreManager getLoreManager() {

        requireInitialized();

        return loreManager;
    }

    public synchronized LoreDAO getLoreDAO() {

        requireInitialized();

        return loreDAO;
    }

    // =====================================================
    // PROFILE SERVICE
    // =====================================================

    public synchronized PlayerProfileService
    getProfileService() {

        requireInitialized();

        return profileService;
    }

    // =====================================================
    // LOCAL PLAYER
    // =====================================================

    public synchronized PlayerProfile getLocalProfile()
            throws Exception {

        requireInitialized();

        return profileService.getProfile();
    }

    public synchronized UUID getLocalPlayerId() {

        requireInitialized();

        return profileService.getLocalPlayerId();
    }

    // =====================================================
    // STATISTICS SERVICE
    // =====================================================

    public synchronized PlayerStatisticsService
    getStatisticsService() {

        requireInitialized();

        return statisticsService;
    }

    // =====================================================
    // ACHIEVEMENT MANAGER
    // =====================================================

    public synchronized AchievementManager
    getAchievementManager() {

        requireInitialized();

        return statisticsService.getAchievementManager();
    }

    // =====================================================
    // SETTINGS SERVICE
    // =====================================================

    public synchronized SettingsService
    getSettingsService() {

        requireInitialized();

        return profileService.getSettingsService();
    }

    // =====================================================
    // MATCH DAO
    // =====================================================

    public synchronized MatchDAO getMatchDAO() {

        requireInitialized();

        return statisticsService.getMatchDAO();
    }

    // =====================================================
    // APPLICATION STATE
    // =====================================================

    public synchronized boolean isInitialized() {

        return initialized;
    }

    private void requireInitialized() {

        if (!initialized) {

            throw new IllegalStateException(
                    "Application context "
                            + "has not been initialized."
            );
        }
    }

    // =====================================================
    // SHUTDOWN
    // =====================================================

    public synchronized void shutdown() {

        initialized = false;

        loreManager = null;

        database.shutdown();
    }

    @Override
    public void close() {

        shutdown();
    }
}
