
package ui.profile;

import app.ApplicationContext;
import game.profile.PlayerProfileService;
import game.statistics.StatisticsSnapshot;

import javax.imageio.ImageIO;
import javax.swing.SwingWorker;
import javax.swing.SwingUtilities;

import java.awt.Image;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ProfileManager {

    private static final Logger LOGGER =
            Logger.getLogger(ProfileManager.class.getName());

    private static final ProfileManager INSTANCE =
            new ProfileManager();

    private static final Path PROFILE_IMAGE_PATH =
            Path.of(
                    System.getProperty("user.home"),
                    ".deustoCluedo",
                    "profile.png"
            );

    private static final Path DEFAULT_IMAGE_PATH =
            Path.of(
                    "innerProy",
                    "ressources",
                    "DefaultProfile.jpg"
            );

    private final ApplicationContext context =
            ApplicationContext.getInstance();

    private boolean profileOpening;

    private ProfileManager() {
    }

    // SINGLETON

    public static ProfileManager getInstance() {
        return INSTANCE;
    }

    // PROFILE SERVICE

    private PlayerProfileService getProfileService()
            throws Exception {

        if (!context.isInitialized()) {
            context.initialize();
        }

        return context.getProfileService();
    }

    // LOAD PROFILE DATA

    public ProfileData getProfileData()
            throws Exception {

        PlayerProfileService service =
                getProfileService();

        StatisticsSnapshot statistics =
                service.getStatistics();

        return new ProfileData(
                service.getDisplayName(),
                Math.toIntExact(statistics.gamesPlayed()),
                Math.toIntExact(statistics.wins()),
                Math.toIntExact(statistics.losses()),
                Math.toIntExact(statistics.totalPoints())
        );
    }

    // PLAYER IDENTITY

    public UUID getPlayerId()
            throws Exception {

        return getProfileService()
                .getLocalPlayerId();
    }

    public String getPlayerName()
            throws Exception {

        return getProfileService()
                .getDisplayName();
    }

    // UPDATE PLAYER NAME

    public void updatePlayerName(String name)
            throws Exception {

        getProfileService().updateName(name);
    }

    // STATISTICS

    public StatisticsSnapshot getStatistics()
            throws Exception {

        return getProfileService()
                .getStatistics();
    }

    // PROFILE IMAGE

    public Image getProfileImage() {

        Image portrait = loadImage(PROFILE_IMAGE_PATH);

        if (portrait != null) {
            return portrait;
        }

        return loadImage(DEFAULT_IMAGE_PATH);
    }

    private Image loadImage(Path path) {

        if (!Files.isRegularFile(path)) {
            return null;
        }

        try {

            return ImageIO.read(path.toFile());

        } catch (Exception exception) {

            LOGGER.log(
                    Level.WARNING,
                    "Unable to load profile image: " + path,
                    exception
            );

            return null;
        }
    }

    // OPEN PROFILE DIALOG

    public void openProfile(Window owner) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> openProfile(owner)
            );

            return;
        }

        if (profileOpening) {
            return;
        }

        profileOpening = true;

        SwingWorker<ProfileView, Void> worker =
                new SwingWorker<>() {

                    @Override
                    protected ProfileView doInBackground()
                            throws Exception {

                        return new ProfileView(
                                getProfileData(),
                                getProfileImage()
                        );
                    }

                    @Override
                    protected void done() {

                        try {

                            ProfileView view = get();

                            if (owner != null
                                    && !owner.isDisplayable()) {
                                return;
                            }

                            ProfileDialog dialog =
                                    new ProfileDialog(
                                            owner,
                                            view.data(),
                                            view.portrait()
                                    );

                            dialog.setVisible(true);

                        } catch (InterruptedException exception) {

                            Thread.currentThread().interrupt();

                        } catch (Exception exception) {

                            LOGGER.log(
                                    Level.WARNING,
                                    "Unable to open player profile",
                                    exception
                            );

                        } finally {

                            profileOpening = false;
                        }
                    }
                };

        worker.execute();
    }

    // INTERNAL PROFILE VIEW

    private record ProfileView(
            ProfileData data,
            Image portrait
    ) {
    }
}
