package ui.noir;


import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.function.Consumer;


public final class NoirFullscreenManager {
    public static final String BORDERLESS_PROPERTY = "deusto.fullscreen.borderless";
    private final JFrame window;
    private final NoirTitleBar titleBar;
    private final NoirWindowResizer windowResizer;
    private Rectangle previousBounds;
    private int previousWindowState;
    private boolean previousResizable;
    private boolean fullscreen;
    private GraphicsDevice fullscreenDevice;
    private Consumer<Boolean> onFullscreenChanged = value -> {};


    public NoirFullscreenManager(JFrame window, NoirTitleBar titleBar, NoirWindowResizer windowResizer) {
        this.window = Objects.requireNonNull(window);
        this.titleBar = Objects.requireNonNull(titleBar);
        this.windowResizer = Objects.requireNonNull(windowResizer);
        installKeyboardActions();
    }


    private void installKeyboardActions() {
        JRootPane root = window.getRootPane();
        InputMap inputMap = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = root.getActionMap();
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleFullscreen");
        actionMap.put("toggleFullscreen", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { toggleFullscreen(); }
        });
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "exitFullscreen");
        actionMap.put("exitFullscreen", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { if (fullscreen) exitFullscreen(); }
            @Override public boolean isEnabled() { return fullscreen; }
        });
    }


    public void toggleFullscreen() { setFullscreen(!fullscreen); }


    public void setFullscreen(boolean enabled) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setFullscreen(enabled));
            return;
        }
        if (enabled == fullscreen) return;
        if (enabled) enterFullscreen(); else exitFullscreen();
    }


    private void enterFullscreen() {
        GraphicsConfiguration configuration = window.getGraphicsConfiguration();
        if (configuration == null) return;
        previousBounds = new Rectangle(window.getBounds());
        previousWindowState = window.getExtendedState();
        previousResizable = window.isResizable();
        fullscreenDevice = configuration.getDevice();
        fullscreen = true;
        window.setExtendedState(JFrame.NORMAL);
        window.setResizable(false);
        titleBar.setVisible(false);
        windowResizer.refresh();
        boolean borderless = Boolean.TRUE.equals(window.getRootPane().getClientProperty(BORDERLESS_PROPERTY));
        if (!borderless && fullscreenDevice.isFullScreenSupported()
                && fullscreenDevice.getFullScreenWindow() == null) {
            fullscreenDevice.setFullScreenWindow(window);
        } else {
            window.setBounds(configuration.getBounds());
        }
        refreshWindow();
        onFullscreenChanged.accept(true);
    }


    private void exitFullscreen() {
        if (!fullscreen) return;
        if (fullscreenDevice != null && fullscreenDevice.getFullScreenWindow() == window) {
            fullscreenDevice.setFullScreenWindow(null);
        }
        fullscreen = false;
        window.setResizable(previousResizable);
        window.setExtendedState(JFrame.NORMAL);
        if (previousBounds != null) window.setBounds(previousBounds);
        window.setExtendedState(previousWindowState);
        titleBar.setVisible(true);
        windowResizer.refresh();
        fullscreenDevice = null;
        refreshWindow();
        onFullscreenChanged.accept(false);
    }


    private void refreshWindow() {
        window.revalidate();
        window.validate();
        window.repaint();
    }


    public boolean isFullscreen() { return fullscreen; }


    public void setOnFullscreenChanged(Consumer<Boolean> listener) {
        onFullscreenChanged = Objects.requireNonNull(listener);
    }
}
