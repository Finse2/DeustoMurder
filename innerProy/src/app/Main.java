package app;

import activation.Screen.MainScreen;
import administration.AdminBootstrap;
import ui.intro.StartupIntro;
import ui.intro.StartupMenuPresentation;
import ui.offline.OfflineMatchScreen;
import ui.settings.SettingsManager;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import ui.intro.TrailerPlayer;

/**
 * Represents the main.
 */
public final class Main {
    /** Logger stored as <code>Logger</code>. */
    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    /**
     * Creates a new <code>Main</code>.
     */
    private Main() {}

    /**
     * Entry point for <code>Main</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        utils.AppPaths.configureDatabase();
        if (Arrays.asList(args).contains("--offline")) {
            OfflineMatchScreen.main(args);
            return;
        }
        ApplicationContext context;

        try (StartupConsole console = new StartupConsole()) {
            console.stage("Preparing application context");
            context = ApplicationContext.getInstance();
            console.done("Application context initialized");
            console.stage("Initializing database and verifying schema");

            try {
                context.initialize(AdminBootstrap.provisionIfRequested().orElse(null));
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Application initialization failed.", e);
                context.shutdown();
                SwingUtilities.invokeLater(() -> showError("Could not initialize DeustoMurder.", e, "Startup Error"));
                return;
            }
            console.done("Database initialization completed");
            console.stage("Loading investigator identity");

            String player = String.valueOf(context.getLocalPlayerId());

            console.done("Local investigator: " + player);

            Runtime.getRuntime().addShutdownHook(new Thread(context::shutdown, "Application-Shutdown"));

            console.done("Shutdown hook registered");
            console.welcome();
        }

        SwingUtilities.invokeLater(() -> {
            int volume;
            try {
                volume = SettingsManager.getInstance()
                        .getSettings()
                        .getEffectiveSoundVolume();
            } catch (RuntimeException e) {
                volume = 65;
            }

            TrailerPlayer.play(volume, () -> {
                try {
                    MainScreen menu = new MainScreen();

                    StartupMenuPresentation.install(menu);

                    if (!menu.isVisible()) {
                        menu.setVisible(true);
                    }

                } catch (RuntimeException e) {
                    LOGGER.log(Level.SEVERE,
                            "Could not open the main menu.", e);

                    context.shutdown();

                    showError("Could not open the main menu.", e,
                            "Application Error");
                }
            });
        });
    }

    /**
     * Shows the error.
     * Delegates to <code>JOptionPane.showMessageDialog</code>.
     *
     * @param message message (<code>String</code>)
     * @param e e (<code>Exception</code>)
     * @param title title (<code>String</code>)
     */
    private static void showError(String message, Exception e, String title) {
        JOptionPane.showMessageDialog(
                null,
                message + "\n" + e.getMessage(),
                title,
                JOptionPane.ERROR_MESSAGE
        );
    }
}