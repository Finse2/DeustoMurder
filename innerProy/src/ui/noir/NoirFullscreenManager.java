
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.function.Consumer;

public final class NoirFullscreenManager {

    private final JFrame window;

    private final NoirTitleBar titleBar;

    private final NoirWindowResizer windowResizer;

    private Rectangle previousBounds;

    private int previousWindowState;

    private boolean previousResizable;

    private boolean fullscreen;

    private GraphicsDevice fullscreenDevice;

    private Consumer<Boolean> onFullscreenChanged =
            value -> {};

    public NoirFullscreenManager(
            JFrame window,
            NoirTitleBar titleBar,
            NoirWindowResizer windowResizer
    ) {

        this.window = Objects.requireNonNull(window);

        this.titleBar = Objects.requireNonNull(titleBar);

        this.windowResizer =
                Objects.requireNonNull(windowResizer);

        installKeyboardActions();
    }

    // KEYBOARD SHORTCUTS

    private void installKeyboardActions() {

        JRootPane root = window.getRootPane();

        InputMap inputMap = root.getInputMap(
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        ActionMap actionMap = root.getActionMap();

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0),
                "toggleFullscreen"
        );

        actionMap.put(
                "toggleFullscreen",

                new AbstractAction() {

                    @Override
                    public void actionPerformed(ActionEvent event) {

                        toggleFullscreen();
                    }
                }
        );

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                "exitFullscreen"
        );

        actionMap.put(
                "exitFullscreen",

                new AbstractAction() {

                    @Override
                    public void actionPerformed(ActionEvent event) {

                        if (fullscreen) {
                            exitFullscreen();
                        }
                    }

                    @Override
                    public boolean isEnabled() {
                        return fullscreen;
                    }
                }
        );
    }

    // TOGGLE FULLSCREEN

    public void toggleFullscreen() {

        setFullscreen(!fullscreen);
    }

    public void setFullscreen(boolean enabled) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setFullscreen(enabled)
            );

            return;
        }

        if (enabled == fullscreen) {
            return;
        }

        if (enabled) {

            enterFullscreen();

        } else {

            exitFullscreen();
        }
    }

    // ENTER FULLSCREEN

    private void enterFullscreen() {

        GraphicsConfiguration configuration =
                window.getGraphicsConfiguration();

        if (configuration == null) {
            return;
        }

        // SAVE CURRENT WINDOW STATE

        previousBounds = new Rectangle(
                window.getBounds()
        );

        previousWindowState =
                window.getExtendedState();

        previousResizable =
                window.isResizable();

        fullscreenDevice =
                configuration.getDevice();

        fullscreen = true;

        // HIDE WINDOW CONTROLS

        window.setExtendedState(JFrame.NORMAL);

        window.setResizable(false);

        titleBar.setVisible(false);

        windowResizer.refresh();

        // ACTIVATE FULLSCREEN

        if (fullscreenDevice.isFullScreenSupported()
                && fullscreenDevice.getFullScreenWindow() == null) {

            fullscreenDevice.setFullScreenWindow(window);

        } else {

            // BORDERLESS FULLSCREEN FALLBACK

            window.setBounds(
                    configuration.getBounds()
            );
        }

        refreshWindow();

        onFullscreenChanged.accept(true);
    }

    // EXIT FULLSCREEN

    private void exitFullscreen() {

        if (!fullscreen) {
            return;
        }

        // RELEASE FULLSCREEN DEVICE

        if (fullscreenDevice != null
                && fullscreenDevice.getFullScreenWindow() == window) {

            fullscreenDevice.setFullScreenWindow(null);
        }

        fullscreen = false;

        // RESTORE WINDOW STATE

        window.setResizable(previousResizable);

        window.setExtendedState(JFrame.NORMAL);

        if (previousBounds != null) {

            window.setBounds(previousBounds);
        }

        window.setExtendedState(previousWindowState);

        titleBar.setVisible(true);

        windowResizer.refresh();

        fullscreenDevice = null;

        refreshWindow();

        onFullscreenChanged.accept(false);
    }

    // REFRESH WINDOW

    private void refreshWindow() {

        window.revalidate();

        window.validate();

        window.repaint();
    }

    // STATE

    public boolean isFullscreen() {

        return fullscreen;
    }

    // CHANGE LISTENER

    public void setOnFullscreenChanged(
            Consumer<Boolean> listener
    ) {

        onFullscreenChanged =
                Objects.requireNonNull(listener);
    }
}
