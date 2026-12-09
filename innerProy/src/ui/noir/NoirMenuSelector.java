package ui.noir;

import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;

/** A shared animated selection marker, used only in the main menu. */
public final class NoirMenuSelector extends JPanel {
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(191, 157, 111);
    /** Ivory stored as <code>Color</code>. */
    private static final Color IVORY = new Color(242, 229, 208);
    /** Muted stored as <code>Color</code>. */
    private static final Color MUTED = new Color(174, 155, 140);
    /** Rose stored as <code>Color</code>. */
    private static final Color ROSE = new Color(219, 151, 160);
    /** Label font stored as <code>Font</code>. */
    private static final Font LABEL_FONT = menuFont();
    /** Detail font stored as <code>Font</code>. */
    private static final Font DETAIL_FONT = new Font("SansSerif", Font.PLAIN, 11);
    /** Width stored as <code>int</code>. */
    private static final int WIDTH = 350, ROW = 54, GAP = 7, DURATION = 210;
    /** Hover gain stored as <code>float</code>. */
    private static final float HOVER_GAIN = .75f, CONFIRM_GAIN = .85f;
    /** Debug stored as <code>boolean</code>. */
    private static final boolean DEBUG = Boolean.getBoolean("deusto.menu.selectorDebug");
    /** Normal marker stored as <code>BufferedImage</code>. */
    private BufferedImage normalMarker, dangerMarker;
    /** Marker width stored as <code>int</code>. */
    private int markerWidth, markerHeight, markerPixelW, markerPixelH;
    /** Marker config stored as <code>GraphicsConfiguration</code>. */
    private GraphicsConfiguration markerConfig;
    /** Target fps stored as <code>int</code>. */
    private int targetFps = 60;
    /** Painted frames stored as <code>int</code>. */
    private int paintedFrames;
    /** First paint stored as <code>long</code>. */
    private long firstPaint, lastPaint;
    /** Buttons stored as <code>MenuButton[]</code>. */
    private final MenuButton[] buttons;
    /** Animation stored as <code>MenuAnimationClock.Subscription</code>. */
    private final MenuAnimationClock.Subscription animation = MenuAnimationClock.subscribe(this::tick);
    /** Selected stored as <code>int</code>. */
    private int selected;
    /** Marker visible stored as <code>boolean</code>. */
    private boolean markerVisible = true;
    /** Focus owner changed stored as <code>java.beans.PropertyChangeListener</code>. */
    private final java.beans.PropertyChangeListener focusOwnerChanged = event -> {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getPermanentFocusOwner();
        if (owner != null && !SwingUtilities.isDescendingFrom(owner, this)) hideMarker();
    };
    /** Active window changed stored as <code>java.beans.PropertyChangeListener</code>. */
    private final java.beans.PropertyChangeListener activeWindowChanged = event -> {
        if (event.getNewValue() != SwingUtilities.getWindowAncestor(this)) hideMarker();
    };
    /** Position stored as <code>double</code>. */
    private double position, origin;
    /** Started stored as <code>long</code>. */
    private long started;
    /** Motion stored as <code>boolean</code>. */
    private boolean motion = true, muted;
    /** Volume stored as <code>int</code>. */
    private int volume = 80;
    /** Hover clip stored as <code>Clip</code>. */
    private Clip hoverClip, confirmClip;
    /** Audio generation stored as <code>int</code>. */
    private int audioGeneration;

    /**
     * Creates a new <code>NoirMenuSelector</code>.
     *
     * @param host host (<code>Runnable</code>)
     * @param join join (<code>Runnable</code>)
     * @param exit exit (<code>Runnable</code>)
     */
    public NoirMenuSelector(Runnable host, Runnable join, Runnable exit) {
        this(host, join, null, exit);
    }

    /**
     * Creates a new <code>NoirMenuSelector</code>.
     *
     * @param host host (<code>Runnable</code>)
     * @param join join (<code>Runnable</code>)
     * @param offline offline (<code>Runnable</code>)
     * @param exit exit (<code>Runnable</code>)
     */
    public NoirMenuSelector(Runnable host, Runnable join, Runnable offline, Runnable exit) {
        super(new GridLayout(offline == null ? 3 : 4, 1, 0, GAP));
        setOpaque(false);
        int count = offline == null ? 3 : 4;
        Dimension size = new Dimension(WIDTH, ROW * count + GAP * (count - 1));
        setPreferredSize(size);
        setMaximumSize(size);
        setMinimumSize(new Dimension(240, size.height));
        setAlignmentX(Component.LEFT_ALIGNMENT);
        MenuButton hostButton = new MenuButton(0, "Host Game", "Open a new investigation", host);
        MenuButton joinButton = new MenuButton(1, "Join Game", "Enter an existing case", join);
        MenuButton exitButton = new MenuButton(count - 1, "Exit Game", "Leave the investigation", exit);
        buttons = offline == null
                ? new MenuButton[]{hostButton, joinButton, exitButton}
                : new MenuButton[]{hostButton, joinButton,
                new MenuButton(2, "Offline Game", "Investigate against artificial detectives", offline),
                exitButton};
        for (MenuButton b : buttons) add(b);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (!isShowing()) {
                animation.stop();
                position = selected;
                stop(hoverClip);
                stop(confirmClip);
            } else configureRefreshRate();
        });
    }

    /**
     * Sets the preferences.
     *
     * @param soundVolume sound volume (<code>int</code>)
     * @param soundMuted sound muted (<code>boolean</code>)
     * @param animations animations (<code>boolean</code>)
     */
    public void setPreferences(int soundVolume, boolean soundMuted, boolean animations) {
        volume = Math.max(0, Math.min(100, soundVolume));
        muted = soundMuted;
        motion = animations;
        if (!motion) {
            animation.stop();
            position = selected;
            repaint();
        }
        updateGain(hoverClip, HOVER_GAIN);
        updateGain(confirmClip, CONFIRM_GAIN);
        if (muted || volume == 0) {
            stop(hoverClip);
            stop(confirmClip);
        }
    }

    /**
     * Hides the marker.
     */
    private void hideMarker() {
        if (!markerVisible) return;
        markerVisible = false;
        animation.stop();
        position = selected;
        repaint();
    }

    /**
     * Selects the value or state handled by this method.
     *
     * @param index index (<code>int</code>)
     * @param sound sound (<code>boolean</code>)
     */
    private void select(int index, boolean sound) {
        if (!buttons[index].isEnabled()) return;
        if (!markerVisible) {
            markerVisible = true;
            position = selected;
            repaint();
        }
        if (index == selected) return;
        selected = index;
        origin = position;
        started = System.nanoTime();
        if (motion && isShowing()) {
            configureRefreshRate();
            if (!animation.isRunning()) {
                paintedFrames = 0;
                firstPaint = lastPaint = 0;
                animation.start();
            }
        } else { animation.stop(); position = selected; }
        if (sound) play(hoverClip, HOVER_GAIN);
        repaint();
    }

    /**
     * Performs the configure refresh rate operation.
     * Updates <code>targetFps</code>.
     */
    private void configureRefreshRate() {
        targetFps = MenuAnimationClock.targetFps();
    }

    /**
     * Performs the tick operation.
     */
    private void tick() {
        double previous = position;
        double t = Math.min(1, (System.nanoTime() - started) / (DURATION * 1_000_000.0));
        double eased = 1 - (1 - t) * (1 - t) * (1 - t);
        position = origin + (selected - origin) * eased;
        boolean done = t >= 1 || !isShowing();
        if (done) {
            position = selected;
            animation.stop();
            if (DEBUG && paintedFrames > 1 && lastPaint > firstPaint) {
                double fps = (paintedFrames - 1) * 1e9 / (lastPaint - firstPaint);
                System.out.printf(java.util.Locale.ROOT,
                        "[Menu selector] target=%d FPS; paints=%d; measured=%.1f paints/s%n",
                        targetFps, paintedFrames, fps);
            }
        }
        repaintMarker(previous, position);
    }

    /**
     * Performs the repaint marker operation.
     *
     * @param oldPosition old position (<code>double</code>)
     * @param newPosition new position (<code>double</code>)
     */
    private void repaintMarker(double oldPosition, double newPosition) {
        int stride = buttons[1].getY() - buttons[0].getY();
        int top = (int)Math.floor(buttons[0].getY() + Math.min(oldPosition, newPosition) * stride) - 2;
        int bottom = (int)Math.ceil(buttons[0].getY() + Math.max(oldPosition, newPosition) * stride + buttons[0].getHeight()) + 2;
        int y = Math.max(0, top);
        int height = Math.min(getHeight(), bottom) - y;
        if (height > 0) repaint(0, y, getWidth(), height);
    }

    /**
     * Performs the navigate operation.
     *
     * @param from from (<code>int</code>)
     * @param direction direction (<code>int</code>)
     */
    private void navigate(int from, int direction) {
        int next = from;
        for (int i = 0; i < buttons.length; i++) {
            next = Math.floorMod(next + direction, buttons.length);
            if (buttons[next].isEnabled()) {
                select(next, true);
                buttons[next].requestFocusInWindow();
                return;
            }
        }
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (!markerVisible || getWidth() < 30 || getHeight() < 30 || buttons == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int w = getWidth(), row = buttons[0].getHeight();
            if (row < 16) return;
            double y = buttons[0].getY() + position * (buttons[1].getY() - buttons[0].getY());
            ensureMarkers(g, w, row);
            BufferedImage image = selected == buttons.length - 1 ? dangerMarker : normalMarker;
            // Native-resolution texture, positioned at fractional logical coordinates.
            AffineTransform placement = AffineTransform.getTranslateInstance(0, y);
            placement.scale(w / (double) image.getWidth(), row / (double) image.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, placement, null);
            if (DEBUG && animation.isRunning()) {
                long now = System.nanoTime();
                if (paintedFrames++ == 0) firstPaint = now;
                lastPaint = now;
            }
        } finally { g.dispose(); }
    }

    /**
     * Ensures the markers.
     *
     * @param g graphics context used for rendering
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     */
    private void ensureMarkers(Graphics2D g, int w, int h) {
        AffineTransform tx = g.getTransform();
        int pw = Math.max(1, (int)Math.ceil(w * Math.max(1, Math.hypot(tx.getScaleX(), tx.getShearY()))));
        int ph = Math.max(1, (int)Math.ceil(h * Math.max(1, Math.hypot(tx.getScaleY(), tx.getShearX()))));
        GraphicsConfiguration gc = g.getDeviceConfiguration();
        if (normalMarker != null && markerWidth == w && markerHeight == h && markerPixelW == pw
                && markerPixelH == ph && markerConfig == gc) return;
        clearMarkers();
        markerWidth = w; markerHeight = h; markerPixelW = pw; markerPixelH = ph; markerConfig = gc;
        normalMarker = renderMarker(gc, w, h, pw, ph, false);
        dangerMarker = renderMarker(gc, w, h, pw, ph, true);
    }

    /**
     * Renders the marker.
     *
     * @param gc gc (<code>GraphicsConfiguration</code>)
     * @param w w (<code>int</code>)
     * @param row row (<code>int</code>)
     * @param pw pw (<code>int</code>)
     * @param ph ph (<code>int</code>)
     * @param danger danger (<code>boolean</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage renderMarker(GraphicsConfiguration gc, int w, int row, int pw, int ph, boolean danger) {
        BufferedImage image = gc == null ? new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB_PRE)
                : gc.createCompatibleImage(pw, ph, Transparency.TRANSLUCENT);
        image.setAccelerationPriority(1f);
        Graphics2D g = image.createGraphics();
        try {
            g.scale(pw / (double)w, ph / (double)row);
            quality(g);
            double y = 0, h = row - 3;
            Path2D shape = marker(1, 1, w - 3, h);
            Color accent = danger ? new Color(113, 32, 45) : new Color(100, 30, 43);
            g.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f, .20f, .72f, 1f},
                    new Color[]{new Color(33, 14, 21, 245), accent, new Color(65, 20, 32, 225), new Color(23, 12, 19, 130)}));
            g.fill(shape);
            g.setStroke(new BasicStroke(1f));
            g.setColor(new Color(191, 157, 111, 130));
            g.draw(shape);
            g.setPaint(new GradientPaint(0, (float) y + 5, new Color(239, 205, 157, 200),
                    0, (float) (y + h), new Color(152, 100, 62, 70)));
            g.fill(new Rectangle2D.Double(2, y + 7, 2, h - 12));
            g.setPaint(new LinearGradientPaint(7, 0, w - 9, 0, new float[]{0, .35f, 1},
                    new Color[]{new Color(229, 190, 132, 175), new Color(191, 157, 111, 80), new Color(191, 157, 111, 0)}));
            g.draw(new Line2D.Double(13, y + 4, w - 15, y + 4));
            g.draw(new Line2D.Double(13, y + h - 2, w - 15, y + h - 2));
            g.clip(shape);
            g.setColor(new Color(255, 220, 180, 13));
            for (int x = 70; x < w; x += 22) g.draw(new Line2D.Double(x, y + h, x + 24, y));
        } finally { g.dispose(); }
        return image;
    }

    /**
     * Clears the markers.
     */
    private void clearMarkers() {
        if (normalMarker != null) normalMarker.flush();
        if (dangerMarker != null) dangerMarker.flush();
        normalMarker = dangerMarker = null;
        markerConfig = null;
    }

    /**
     * Returns the result of the marker operation.
     *
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param w w (<code>double</code>)
     * @param h h (<code>double</code>)
     * @return the resulting <code>Path2D</code> value
     */
    private static Path2D marker(double x, double y, double w, double h) {
        Path2D p = new Path2D.Double();
        p.moveTo(x + 9, y); p.lineTo(x + w - 14, y); p.lineTo(x + w, y + h / 2);
        p.lineTo(x + w - 14, y + h); p.lineTo(x + 9, y + h);
        p.lineTo(x, y + h - 9); p.lineTo(x, y + 9); p.closePath();
        return p;
    }

    /**
     * Returns the result of the menu font operation.
     *
     * @return the resulting <code>Font</code> value
     */
    private static Font menuFont() {
        Font font = new Font("Georgia", Font.PLAIN, 20);
        return "Dialog".equalsIgnoreCase(font.getFamily()) ? new Font("Serif", Font.PLAIN, 20) : font;
    }

    /**
     * Performs the quality operation.
     *
     * @param g graphics context used for rendering
     */
    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /**
     * Represents the menu button.
     * Extends <code>JButton</code>.
     */
    private final class MenuButton extends JButton {
        /** Index stored as <code>int</code>. */
        private final int index;
        /** Detail stored as <code>String</code>. */
        private final String detail;
        /**
         * Creates a new <code>MenuButton</code>.
         *
         * @param index index (<code>int</code>)
         * @param title title (<code>String</code>)
         * @param detail detail (<code>String</code>)
         * @param action action (<code>Runnable</code>)
         */
        MenuButton(int index, String title, String detail, Runnable action) {
            super(title);
            this.index = index;
            this.detail = detail;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(true);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleDescription(detail);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    Window window = SwingUtilities.getWindowAncestor(NoirMenuSelector.this);
                    if (window != null && window.isActive()) select(index, true);
                }
                @Override public void mouseExited(MouseEvent e) {
                    SwingUtilities.invokeLater(() -> {
                        if (!NoirMenuSelector.this.isShowing()) { hideMarker(); return; }
                        try { if (NoirMenuSelector.this.getMousePosition(true) == null) hideMarker(); }
                        catch (HeadlessException ignored) { hideMarker(); }
                    });
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    Window window = SwingUtilities.getWindowAncestor(NoirMenuSelector.this);
                    if (window != null && window.isActive()) select(index, true);
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) {
                    switch (e.getCause()) {
                        case TRAVERSAL_FORWARD, TRAVERSAL_BACKWARD, TRAVERSAL_UP, TRAVERSAL_DOWN -> select(index, false);
                        default -> repaint();
                    }
                }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
            addActionListener(e -> {
                select(index, false);
                play(confirmClip, CONFIRM_GAIN);
                action.run();
            });
            bind("UP", "previous", -1);
            bind("DOWN", "next", 1);
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
            getActionMap().put("activate", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { doClick(0); }
            });
        }

        /**
         * Performs the bind operation.
         *
         * @param key key (<code>String</code>)
         * @param name name (<code>String</code>)
         * @param direction direction (<code>int</code>)
         */
        private void bind(String key, String name, int direction) {
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), name);
            getActionMap().put(name, new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { navigate(index, direction); }
            });
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                quality(g);
                int w = getWidth(), h = getHeight();
                boolean active = markerVisible && selected == index;
                Color text = !isEnabled() ? new Color(104, 93, 88) : active ? IVORY : index == buttons.length - 1 ? ROSE : new Color(218, 204, 186);
                if (getModel().isPressed()) {
                    g.setColor(new Color(235, 185, 126, 28));
                    g.fill(marker(1, 1, w - 3, h - 3));
                }
                int cy = h / 2;
                g.setStroke(new BasicStroke(1.25f));
                g.setColor(active ? GOLD : new Color(151, 128, 101));
                Path2D diamond = new Path2D.Double();
                diamond.moveTo(20, cy - 7); diamond.lineTo(27, cy); diamond.lineTo(20, cy + 7); diamond.lineTo(13, cy); diamond.closePath();
                g.draw(diamond);
                if (active) g.fill(new Ellipse2D.Double(18.5, cy - 1.5, 3, 3));
                g.setFont(LABEL_FONT);
                g.setColor(text);
                g.drawString(getText().toUpperCase(java.util.Locale.ROOT), 40, cy - 1);
                g.setFont(DETAIL_FONT);
                g.setColor(active ? new Color(222, 198, 180) : MUTED);
                g.drawString(detail, 41, cy + 15);
                g.setColor(active ? IVORY : new Color(149, 122, 103, 140));
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int x = w - 26;
                g.draw(new Line2D.Double(x, cy - 5, x + 5, cy));
                g.draw(new Line2D.Double(x + 5, cy, x, cy + 5));
            } finally { g.dispose(); }
        }
    }

    /**
     * Adds the notify.
     */
    @Override public void addNotify() {
        super.addNotify();
        KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        manager.addPropertyChangeListener("permanentFocusOwner", focusOwnerChanged);
        manager.addPropertyChangeListener("activeWindow", activeWindowChanged);
        final int generation = ++audioGeneration;
        new SwingWorker<Clip[], Void>() {
            @Override protected Clip[] doInBackground() {
                return new Clip[]{load("menu_select.wav"), load("menu_confirm.wav")};
            }
            @Override protected void done() {
                try {
                    Clip[] clips = get();
                    if (generation != audioGeneration || !isDisplayable()) {
                        close(clips[0]); close(clips[1]); return;
                    }
                    close(hoverClip); close(confirmClip);
                    hoverClip = clips[0]; confirmClip = clips[1];
                    updateGain(hoverClip, HOVER_GAIN); updateGain(confirmClip, CONFIRM_GAIN);
                } catch (Exception ex) { /* Audio is optional; the menu remains usable. */ }
            }
        }.execute();
    }

    /**
     * Removes the notify.
     */
    @Override public void removeNotify() {
        KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        manager.removePropertyChangeListener("permanentFocusOwner", focusOwnerChanged);
        manager.removePropertyChangeListener("activeWindow", activeWindowChanged);
        ++audioGeneration;
        animation.stop();
        close(hoverClip); close(confirmClip);
        hoverClip = confirmClip = null;
        clearMarkers();
        super.removeNotify();
    }

    /**
     * Loads the value or state handled by this method.
     *
     * @param filename filename (<code>String</code>)
     * @return the resulting <code>Clip</code> value
     */
    private static Clip load(String filename) {
        Clip clip = null;
        Path[] paths = {utils.AppPaths.resolve("innerProy", "ressources", "CinematicMenu", "audio", filename),
                utils.AppPaths.resolve("ressources", "CinematicMenu", "audio", filename)};
        try {
            InputStream raw = null;
            for (Path path : paths) if (Files.isRegularFile(path)) { raw = Files.newInputStream(path); break; }
            if (raw == null) raw = NoirMenuSelector.class.getResourceAsStream("/CinematicMenu/audio/" + filename);
            if (raw == null) return null;
            try (InputStream input = new BufferedInputStream(raw); AudioInputStream stream = AudioSystem.getAudioInputStream(input)) {
                clip = AudioSystem.getClip();
                clip.open(stream);
                return clip;
            }
        } catch (Exception ex) { close(clip); return null; }
    }

    /**
     * Updates the gain.
     *
     * @param clip clip (<code>Clip</code>)
     * @param factor factor (<code>float</code>)
     */
    private void updateGain(Clip clip, float factor) {
        if (clip == null || !clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        gain(clip, factor);
    }

    /**
     * Performs the gain operation.
     *
     * @param clip clip (<code>Clip</code>)
     * @param factor factor (<code>float</code>)
     */
    private void gain(Clip clip, float factor) {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        FloatControl control = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
        double linear = muted ? 0 : volume / 100.0 * factor;
        float db = linear <= 0 ? control.getMinimum() : (float)(20 * Math.log10(linear));
        control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), db)));
    }

    /**
     * Performs the play operation.
     *
     * @param clip clip (<code>Clip</code>)
     * @param factor factor (<code>float</code>)
     */
    private void play(Clip clip, float factor) {
        if (clip == null || muted || volume == 0 || !isShowing()) return;
        try { stop(clip); gain(clip, factor); clip.setFramePosition(0); clip.start(); }
        catch (IllegalStateException ignored) { }
    }
    /**
     * Stops the value or state handled by this method.
     *
     * @param clip clip (<code>Clip</code>)
     */
    private static void stop(Clip clip) { if (clip != null && clip.isOpen()) clip.stop(); }
    /**
     * Closes the resources managed by this object.
     *
     * @param clip clip (<code>Clip</code>)
     */
    private static void close(Clip clip) { if (clip != null) { clip.stop(); clip.close(); } }
}
