package ui.noir;


import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.function.Consumer;


/**
 * Represents the noir fullscreen manager.
 */
public final class NoirFullscreenManager {
    /** Borderless property stored as <code>String</code>. */
    public static final String BORDERLESS_PROPERTY = "deusto.fullscreen.borderless";
    /** Window stored as <code>JFrame</code>. */
    private final JFrame window;
    /** Title bar stored as <code>NoirTitleBar</code>. */
    private final NoirTitleBar titleBar;
    /** Window resizer stored as <code>NoirWindowResizer</code>. */
    private final NoirWindowResizer windowResizer;
    /** Previous bounds stored as <code>Rectangle</code>. */
    private Rectangle previousBounds;
    /** Previous window state stored as <code>int</code>. */
    private int previousWindowState;
    /** Previous resizable stored as <code>boolean</code>. */
    private boolean previousResizable;
    /** Fullscreen stored as <code>boolean</code>. */
    private boolean fullscreen;
    /** Fullscreen device stored as <code>GraphicsDevice</code>. */
    private GraphicsDevice fullscreenDevice;
    /** On fullscreen changed stored as <code>Consumer&lt;Boolean&gt;</code>. */
    private Consumer<Boolean> onFullscreenChanged = value -> {};


    /**
     * Creates a new <code>NoirFullscreenManager</code>.
     *
     * @param window window (<code>JFrame</code>)
     * @param titleBar title bar (<code>NoirTitleBar</code>)
     * @param windowResizer window resizer (<code>NoirWindowResizer</code>)
     */
    public NoirFullscreenManager(JFrame window, NoirTitleBar titleBar, NoirWindowResizer windowResizer) {
        this.window = Objects.requireNonNull(window);
        this.titleBar = Objects.requireNonNull(titleBar);
        this.windowResizer = Objects.requireNonNull(windowResizer);
        installKeyboardActions();
    }


    /**
     * Performs the install keyboard actions operation.
     */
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


    /**
     * Performs the toggle fullscreen operation.
     * Delegates to <code>setFullscreen</code>.
     */
    public void toggleFullscreen() { setFullscreen(!fullscreen); }


    /**
     * Sets the fullscreen.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    public void setFullscreen(boolean enabled) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setFullscreen(enabled));
            return;
        }
        if (enabled == fullscreen) return;
        if (enabled) enterFullscreen(); else exitFullscreen();
    }


    /**
     * Performs the enter fullscreen operation.
     */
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


    /**
     * Performs the exit fullscreen operation.
     */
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


    /**
     * Refreshes the window.
     */
    private void refreshWindow() {
        window.revalidate();
        window.validate();
        window.repaint();
    }


    /**
     * Reports whether fullscreen applies.
     * Reads <code>fullscreen</code>.
     *
     * @return whether fullscreen applies
     */
    public boolean isFullscreen() { return fullscreen; }


    /**
     * Sets the on fullscreen changed.
     * Updates <code>onFullscreenChanged</code>.
     *
     * @param listener listener to use for notifications
     */
    public void setOnFullscreenChanged(Consumer<Boolean> listener) {
        onFullscreenChanged = Objects.requireNonNull(listener);
    }
}
