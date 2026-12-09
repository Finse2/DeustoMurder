
package game.profile;

import achievements.AchievementManager;

import game.settings.SettingsService;
import game.statistics.StatisticsSnapshot;

import model.PlayerProfile;

import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.PlayerDAO;
import utils.JDBC.DAO.StatisticsDAO;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the player profile service.
 */
public final class PlayerProfileService {

    /** Identity manager stored as <code>PlayerIdentityManager</code>. */
    private final PlayerIdentityManager identityManager;
    /** Player DAO stored as <code>PlayerDAO</code>. */
    private final PlayerDAO playerDAO;
    /** Statistics DAO stored as <code>StatisticsDAO</code>. */
    private final StatisticsDAO statisticsDAO;
    /** Achievement manager stored as <code>AchievementManager</code>. */
    private final AchievementManager achievementManager;
    /** Settings service stored as <code>SettingsService</code>. */
    private final SettingsService settingsService;

    /** Profile image path stored as <code>Path</code>. */
    private final Path profileImagePath;

    /** Local player ID stored as <code>UUID</code>. */
    private UUID localPlayerId;

    /** Initialized stored as <code>boolean</code>. */
    private boolean initialized;

    // CONSTRUCTORS

    /**
     * Creates a new <code>PlayerProfileService</code>.
     */
    public PlayerProfileService() {

        this(
                DatabaseService.getInstance(),
                new PlayerIdentityManager()
        );
    }

    /**
     * Creates a new <code>PlayerProfileService</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     * @param identityManager identity manager (<code>PlayerIdentityManager</code>)
     */
    public PlayerProfileService(
            DatabaseService database,
            PlayerIdentityManager identityManager
    ) {

        this(
                database,
                identityManager,
                Path.of(
                        System.getProperty("user.home"),
                        ".deustoCluedo",
                        "profile.png"
                )
        );
    }

    /**
     * Creates a new <code>PlayerProfileService</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     * @param identityManager identity manager (<code>PlayerIdentityManager</code>)
     * @param profileImagePath profile image path (<code>Path</code>)
     */
    public PlayerProfileService(
            DatabaseService database,
            PlayerIdentityManager identityManager,
            Path profileImagePath
    ) {

        Objects.requireNonNull(database);

        this.identityManager =
                Objects.requireNonNull(identityManager);

        this.profileImagePath =
                Objects.requireNonNull(profileImagePath);

        this.playerDAO =
                new PlayerDAO(database);

        this.statisticsDAO =
                new StatisticsDAO(database);

        this.achievementManager =
                new AchievementManager(database);

        this.settingsService =
                new SettingsService(database);
    }

    // INITIALIZE LOCAL PLAYER

    /**
     * Initializes the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param defaultName default name (<code>String</code>)
     * @return the resulting <code>PlayerProfile</code> value
     * @throws Exception if the operation reports this exception
     */
    public synchronized PlayerProfile initialize(
            String defaultName
    ) throws Exception {

        if (initialized) {

            return getProfile();
        }

        localPlayerId =
                identityManager.getOrCreateIdentity();

        PlayerProfile profile =
                playerDAO.getPlayer(localPlayerId)
                        .orElse(null);

        if (profile == null) {

            profile = playerDAO.getOrCreatePlayer(
                    localPlayerId,
                    defaultName
            );
        }

        // Import an existing profile picture.

        if (!profile.hasProfileImage()
                && Files.isRegularFile(profileImagePath)) {

            playerDAO.updateProfileImage(
                    localPlayerId,
                    profileImagePath.toAbsolutePath()
                            .toString()
            );
        }

        // INITIALIZE STATISTICS

        statisticsDAO.getOrCreateStatistics(
                localPlayerId
        );

        // INITIALIZE ACHIEVEMENTS

        achievementManager.initializeAchievements();

        achievementManager.synchronizeStatistics(
                localPlayerId
        );

        // INITIALIZE SETTINGS

        settingsService.initialize(
                localPlayerId
        );

        // UPDATE LAST SEEN

        playerDAO.updateLastSeen(
                localPlayerId
        );

        initialized = true;

        return getProfile();
    }

    // GET LOCAL PROFILE

    /**
     * Returns the profile.
     * Execution is synchronized on the method's monitor.
     *
     * @return the profile
     * @throws Exception if the operation reports this exception
     */
    public synchronized PlayerProfile getProfile()
            throws Exception {

        requireInitialized();

        return playerDAO.getPlayer(localPlayerId)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Local profile does not exist."
                        )
                );
    }

    // GET PERMANENT PLAYER ID

    /**
     * Returns the local player ID.
     * Execution is synchronized on the method's monitor.
     *
     * @return the local player ID
     */
    public synchronized UUID getLocalPlayerId() {

        requireInitialized();

        return localPlayerId;
    }

    // GET DISPLAY NAME

    /**
     * Returns the display name.
     *
     * @return the display name
     * @throws Exception if the operation reports this exception
     */
    public String getDisplayName()
            throws Exception {

        return getProfile().getDisplayName();
    }

    // CHANGE DISPLAY NAME

    /**
     * Updates the name.
     * Execution is synchronized on the method's monitor.
     *
     * @param newName new name (<code>String</code>)
     * @throws Exception if the operation reports this exception
     */
    public synchronized void updateName(
            String newName
    ) throws Exception {

        requireInitialized();

        Objects.requireNonNull(newName);

        String normalized = newName.trim();

        if (normalized.isEmpty()
                || normalized.length() > 64) {

            throw new IllegalArgumentException(
                    "Player name must contain "
                            + "between 1 and 64 characters."
            );
        }

        if (!playerDAO.updateName(
                localPlayerId,
                normalized
        )) {

            throw new IllegalStateException(
                    "Could not update player name."
            );
        }
    }

    // UPDATE PROFILE IMAGE REFERENCE

    /**
     * Updates the profile image.
     * Execution is synchronized on the method's monitor.
     *
     * @param image image (<code>Path</code>)
     * @throws Exception if the operation reports this exception
     */
    public synchronized void updateProfileImage(
            Path image
    ) throws Exception {

        requireInitialized();

        Objects.requireNonNull(image);

        if (!Files.isRegularFile(image)) {

            throw new IllegalArgumentException(
                    "Profile image does not exist."
            );
        }

        if (!playerDAO.updateProfileImage(
                localPlayerId,
                image.toAbsolutePath().toString()
        )) {

            throw new IllegalStateException(
                    "Could not update profile image."
            );
        }
    }

    // REMOVE PROFILE IMAGE REFERENCE

    /**
     * Removes the profile image.
     * Execution is synchronized on the method's monitor.
     *
     * @throws Exception if the operation reports this exception
     */
    public synchronized void removeProfileImage()
            throws Exception {

        requireInitialized();

        playerDAO.removeProfileImage(
                localPlayerId
        );
    }

    // GET LOCAL STATISTICS

    /**
     * Returns the statistics.
     * Execution is synchronized on the method's monitor.
     *
     * @return the statistics
     * @throws Exception if the operation reports this exception
     */
    public synchronized StatisticsSnapshot getStatistics()
            throws Exception {

        requireInitialized();

        return statisticsDAO.getOrCreateStatistics(
                localPlayerId
        );
    }

    // GET SERVICES

    /**
     * Returns the settings service.
     * Reads <code>settingsService</code>.
     *
     * @return the settings service
     */
    public SettingsService getSettingsService() {

        return settingsService;
    }

    /**
     * Returns the achievement manager.
     * Reads <code>achievementManager</code>.
     *
     * @return the achievement manager
     */
    public AchievementManager getAchievementManager() {

        return achievementManager;
    }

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

    // STATE VALIDATION

    /**
     * Performs the require initialized operation.
     */
    private void requireInitialized() {

        if (!initialized) {

            throw new IllegalStateException(
                    "Player profile service "
                            + "has not been initialized."
            );
        }
    }
}
