
package ui.curtain;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

public final class NoirCurtainPanel extends JPanel {

    // COLORS

    private static final Color DARK_RED =
            new Color(41, 16, 21);

    private static final Color GOLD =
            new Color(197, 160, 89);

    private static final Color BLACK =
            new Color(16, 13, 11);

    // ASSETS

    private static final String ASSETS_PATH =
            "innerProy/ressources/curtain/";

    private final BufferedImage curtainTexture =
            loadImage("curtain_texture.png");

    private final BufferedImage murderBanner =
            loadOfficialLogo();

    private final BufferedImage curtainHandle =
            loadImage("curtain_handle.png");

    // CONFIGURATION

    private static final int HANDLE_WIDTH = 180;
    private static final int HANDLE_HEIGHT = 48;
    private static final int HANDLE_OVERLAP = 32;
    private static final int HANDLE_CLOSED_OFFSET = 20;
    private static final int HANDLE_OPEN_OFFSET = 10;

    private static final int RAIL_HEIGHT = 12;

    private static final int ANIMATION_DELAY = 16;

    private static final double ANIMATION_SPEED = 0.085;

    // ANIMATION STATE

    private double progress = 0.0;
    private double target = 0.0;

    private int dragStartY;
    private double dragStartProgress;

    private boolean dragging = false;
    private boolean hovered = false;

    private final Timer animationTimer;

    // CONSTRUCTOR

    public NoirCurtainPanel() {

        setOpaque(false);

        setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        animationTimer = new Timer(
                ANIMATION_DELAY,
                e -> animateCurtain()
        );

        installMouseControls();
    }

    // MOUSE CONTROLS

    private void installMouseControls() {

        MouseAdapter mouse = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent e) {

                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }

                if (!getHandleBounds().contains(e.getPoint())) {
                    return;
                }

                animationTimer.stop();

                dragging = true;

                dragStartY = e.getYOnScreen();

                dragStartProgress = progress;
            }

            @Override
            public void mouseDragged(MouseEvent e) {

                if (!dragging) {
                    return;
                }

                int distance =
                        e.getYOnScreen() - dragStartY;

                progress = clamp(
                        dragStartProgress
                                + (double) distance
                                / Math.max(1, getCurtainTravel())
                );

                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {

                if (!dragging
                        || !SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }

                dragging = false;

                int distance =
                        e.getYOnScreen() - dragStartY;

                // CLICK

                if (Math.abs(distance) < 5) {

                    target = progress < 0.5
                            ? 1.0
                            : 0.0;

                } else {

                    // DRAG

                    target = progress >= 0.5
                            ? 1.0
                            : 0.0;
                }

                animationTimer.start();
            }

            @Override
            public void mouseMoved(MouseEvent e) {

                boolean inside =
                        getHandleBounds().contains(
                                e.getPoint()
                        );

                if (hovered != inside) {

                    hovered = inside;

                    setCursor(
                            Cursor.getPredefinedCursor(
                                    hovered
                                            ? Cursor.HAND_CURSOR
                                            : Cursor.DEFAULT_CURSOR
                            )
                    );

                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {

                hovered = false;

                repaint();
            }
        };

        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    // ANIMATION

    private void animateCurtain() {

        double difference = target - progress;

        if (Math.abs(difference) < 0.002) {

            progress = target;

            animationTimer.stop();

        } else {

            progress += difference * ANIMATION_SPEED;
        }

        repaint();
    }

    public void openCurtain() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(this::openCurtain);

            return;
        }

        dragging = false;

        target = 1.0;

        animationTimer.start();
    }

    public void closeCurtain() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(this::closeCurtain);

            return;
        }

        dragging = false;

        target = 0.0;

        animationTimer.start();
    }

    public void toggleCurtain() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(this::toggleCurtain);

            return;
        }

        if (target >= 0.5) {

            closeCurtain();

        } else {

            openCurtain();
        }
    }

    public boolean isCurtainOpen() {

        return progress >= 0.998;
    }

    public boolean isCurtainClosed() {

        return progress <= 0.002;
    }

    public boolean isAnimating() {

        return animationTimer.isRunning();
    }

    private double clamp(double value) {

        return Math.max(
                0.0,
                Math.min(1.0, value)
        );
    }

    // CURTAIN GEOMETRY

    private int getCurtainTravel() {

        return Math.max(0, getHeight());
    }

    private int getCurtainHeight() {

        return (int) Math.round(
                getCurtainTravel() * progress
        );
    }

    private Rectangle getHandleBounds() {

        int width = Math.min(
                HANDLE_WIDTH,
                getWidth()
        );

        int height = Math.min(
                HANDLE_HEIGHT,
                getHeight()
        );

        int x = (getWidth() - width) / 2;

        double closedY = -HANDLE_CLOSED_OFFSET;

        double openY = getHeight()
                - height
                + HANDLE_OPEN_OFFSET;

        int y = (int) Math.round(
                closedY + (openY - closedY) * progress
        );

        return new Rectangle(
                x,
                y,
                width,
                height
        );
    }

    // MOUSE TRANSPARENCY

    @Override
    public boolean contains(int x, int y) {

        if (getHandleBounds().contains(x, y)) {

            return true;
        }

        return x >= 0
                && x < getWidth()
                && y >= 0
                && y < getCurtainHeight();
    }

    // RENDERING

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        Graphics2D g2 =
                (Graphics2D) graphics.create();

        try {

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_ALPHA_INTERPOLATION,
                    RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            int curtainHeight = getCurtainHeight();

            if (curtainHeight > 0) {

                paintFabric(g2, curtainHeight);

                paintLighting(g2, curtainHeight);

                paintBanner(g2, curtainHeight);

                paintBottomRail(g2, curtainHeight);
            }

            paintHandle(g2);

        } finally {

            g2.dispose();
        }
    }

    // VELVET FABRIC

    private void paintFabric(
            Graphics2D g2,
            int height
    ) {

        if (curtainTexture == null) {

            paintFallbackFabric(g2, height);

            return;
        }

        Graphics2D fabric =
                (Graphics2D) g2.create();

        try {

            fabric.clipRect(
                    0, 0,
                    getWidth(), height
            );

            int fullHeight = getCurtainTravel();

            // The texture moves vertically without
            // changing its size during the animation.

            fabric.drawImage(
                    curtainTexture,
                    0,
                    height - fullHeight,
                    getWidth(),
                    fullHeight,
                    null
            );

            // Dark noir color correction.

            fabric.setColor(
                    new Color(12, 5, 8, 85)
            );

            fabric.fillRect(
                    0, 0,
                    getWidth(), height
            );

        } finally {

            fabric.dispose();
        }
    }

    private void paintFallbackFabric(
            Graphics2D g2,
            int height
    ) {

        int foldWidth = 45;

        for (int x = 0;
             x < getWidth();
             x += foldWidth) {

            g2.setPaint(
                    new GradientPaint(
                            x, 0,
                            DARK_RED,
                            x + foldWidth / 2f, 0,
                            new Color(87, 30, 40),
                            true
                    )
            );

            g2.fillRect(
                    x, 0,
                    foldWidth, height
            );
        }
    }

    // CINEMATIC LIGHTING

    private void paintLighting(
            Graphics2D g2,
            int height
    ) {

        if (getWidth() <= 0 || height <= 0) {
            return;
        }

        Graphics2D light =
                (Graphics2D) g2.create();

        try {

            light.clipRect(
                    0, 0,
                    getWidth(), height
            );

            float radius = Math.max(
                    1f,
                    getWidth() * 0.65f
            );

            light.setPaint(
                    new RadialGradientPaint(
                            getWidth() / 2f,
                            height * 0.45f,
                            radius,
                            new float[]{
                                    0f,
                                    0.45f,
                                    1f
                            },
                            new Color[]{
                                    new Color(220, 170, 95, 25),
                                    new Color(0, 0, 0, 15),
                                    new Color(0, 0, 0, 140)
                            }
                    )
            );

            light.fillRect(
                    0, 0,
                    getWidth(), height
            );

        } finally {

            light.dispose();
        }
    }

    // OFFICIAL DEUSTOMURDER LOGO

    private void paintBanner(
            Graphics2D g2,
            int curtainHeight
    ) {

        if (progress < 0.35) {
            return;
        }

        double reveal = clamp(
                (progress - 0.35) / 0.65
        );

        double eased =
                reveal * reveal
                        * (3.0 - 2.0 * reveal);

        double animationScale =
                0.88 + eased * 0.12;

        if (murderBanner == null) {

            paintFallbackBanner(
                    g2,
                    curtainHeight,
                    (float) eased
            );

            return;
        }

        int maxWidth =
                (int) (getWidth() * 0.68);

        int maxHeight =
                (int) (curtainHeight * 0.58);

        double imageScale = Math.min(
                (double) maxWidth
                        / murderBanner.getWidth(),

                (double) maxHeight
                        / murderBanner.getHeight()
        );

        imageScale *= animationScale;

        int width = (int) (
                murderBanner.getWidth() * imageScale
        );

        int height = (int) (
                murderBanner.getHeight() * imageScale
        );

        if (width <= 0 || height <= 0) {
            return;
        }

        int x = (getWidth() - width) / 2;

        int y = (curtainHeight - height) / 2
                - (int) ((1.0 - eased) * 18);

        Graphics2D banner =
                (Graphics2D) g2.create();

        try {

            banner.clipRect(
                    0, 0,
                    getWidth(), curtainHeight
            );

            banner.setComposite(
                    AlphaComposite.getInstance(
                            AlphaComposite.SRC_OVER,
                            (float) eased
                    )
            );

            // SHADOW

            banner.setColor(
                    new Color(0, 0, 0, 80)
            );

            banner.fillRoundRect(
                    x + 5,
                    y + 9,
                    width,
                    height,
                    8, 8
            );

            // OFFICIAL IMAGE

            banner.drawImage(
                    murderBanner,
                    x, y,
                    width, height,
                    null
            );

        } finally {

            banner.dispose();
        }
    }

    private void paintFallbackBanner(
            Graphics2D g2,
            int height,
            float opacity
    ) {

        Graphics2D banner =
                (Graphics2D) g2.create();

        try {

            banner.clipRect(
                    0, 0,
                    getWidth(), height
            );

            banner.setComposite(
                    AlphaComposite.getInstance(
                            AlphaComposite.SRC_OVER,
                            opacity
                    )
            );

            int fontSize = Math.max(
                    14,
                    Math.min(48, getWidth() / 16)
            );

            banner.setFont(
                    new Font(
                            "Georgia",
                            Font.BOLD,
                            fontSize
                    )
            );

            banner.setColor(GOLD);

            String text = "DEUSTOMURDER";

            FontMetrics fm =
                    banner.getFontMetrics();

            banner.drawString(
                    text,
                    (getWidth() - fm.stringWidth(text)) / 2,
                    height / 2
            );

        } finally {

            banner.dispose();
        }
    }

    // BOTTOM METALLIC RAIL

    private void paintBottomRail(
            Graphics2D g2,
            int height
    ) {

        if (height <= 0 || getWidth() <= 0) {
            return;
        }

        int railHeight =
                Math.min(RAIL_HEIGHT, height);

        int y = height - railHeight;

        g2.setPaint(
                new LinearGradientPaint(
                        0, y,
                        0, y + railHeight,
                        new float[]{
                                0f,
                                0.25f,
                                0.50f,
                                0.75f,
                                1f
                        },
                        new Color[]{
                                new Color(49, 30, 13),
                                new Color(142, 100, 46),
                                new Color(218, 180, 104),
                                new Color(151, 105, 46),
                                new Color(45, 28, 12)
                        }
                )
        );

        g2.fillRect(
                0,
                y,
                getWidth(),
                railHeight
        );

        g2.setColor(
                new Color(235, 201, 140, 170)
        );

        g2.drawLine(
                0,
                y,
                getWidth(),
                y
        );

        g2.setColor(
                new Color(0, 0, 0, 150)
        );

        g2.drawLine(
                0,
                height - 1,
                getWidth(),
                height - 1
        );
    }

    // CURTAIN HANDLE

    private void paintHandle(Graphics2D g2) {

        Rectangle handle =
                getHandleBounds();

        if (handle.width <= 0 || handle.height <= 0) {
            return;
        }

        // Metallic support connecting the handle
        // to the bottom of the curtain.

        paintHandleMount(g2, handle);

        if (curtainHandle == null) {

            paintFallbackHandle(g2, handle);

            return;
        }

        double scale = Math.min(
                (double) handle.width
                        / curtainHandle.getWidth(),

                (double) handle.height
                        / curtainHandle.getHeight()
        );

        int width = Math.max(
                1,
                (int) (curtainHandle.getWidth() * scale)
        );

        int height = Math.max(
                1,
                (int) (curtainHandle.getHeight() * scale)
        );

        int x = handle.x
                + (handle.width - width) / 2;

        int y = handle.y
                + (handle.height - height) / 2;

        g2.drawImage(
                curtainHandle,
                x, y,
                width, height,
                null
        );
    }

    private void paintHandleMount(
            Graphics2D g2,
            Rectangle handle
    ) {

        if (hovered || dragging) {

            g2.setPaint(
                    new RadialGradientPaint(
                            (float) handle.getCenterX(),
                            (float) handle.getCenterY(),
                            Math.max(1f, handle.width / 2f),
                            new float[]{
                                    0f, 0.65f, 1f
                            },
                            new Color[]{
                                    new Color(218, 175, 95, 85),
                                    new Color(218, 175, 95, 30),
                                    new Color(218, 175, 95, 0)
                            }
                    )
            );

            g2.fillRoundRect(
                    handle.x - 10,
                    handle.y - 5,
                    handle.width + 20,
                    handle.height + 10,
                    20, 20
            );
        }
    }

    private void paintFallbackHandle(
            Graphics2D g2,
            Rectangle handle
    ) {

        g2.setPaint(
                new GradientPaint(
                        handle.x,
                        handle.y,
                        new Color(175, 130, 65),
                        handle.x,
                        handle.y + handle.height,
                        BLACK
                )
        );

        g2.fillRoundRect(
                handle.x,
                handle.y,
                handle.width,
                handle.height,
                12, 12
        );

        g2.setColor(GOLD);

        g2.drawRoundRect(
                handle.x,
                handle.y,
                handle.width - 1,
                handle.height - 1,
                12, 12
        );

        int centerX =
                handle.x + handle.width / 2;

        int centerY =
                handle.y + handle.height / 2;

        int direction =
                progress < 0.5 ? 1 : -1;

        g2.setStroke(
                new BasicStroke(
                        2f,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                )
        );

        g2.drawLine(
                centerX - 7,
                centerY - 4 * direction,
                centerX,
                centerY + 4 * direction
        );

        g2.drawLine(
                centerX,
                centerY + 4 * direction,
                centerX + 7,
                centerY - 4 * direction
        );
    }

    // IMAGE LOADING

    private BufferedImage loadImage(String fileName) {

        return loadResource(
                "/curtain/" + fileName,
                utils.AppPaths.resolve(ASSETS_PATH, fileName),
                utils.AppPaths.resolve("ressources", "curtain", fileName)
        );
    }

    private BufferedImage loadOfficialLogo() {

        return loadResource(
                "/deustomurder_logo.png",

                utils.AppPaths.resolve(
                        "innerProy",
                        "ressources",
                        "deustomurder_logo.png"
                ),

                utils.AppPaths.resolve(
                        "ressources",
                        "deustomurder_logo.png"
                )
        );
    }

    private BufferedImage loadResource(
            String resourcePath,
            Path... paths
    ) {

        // CLASSPATH

        try (InputStream resource =
                     getClass().getResourceAsStream(resourcePath)) {

            if (resource != null) {

                BufferedImage image =
                        ImageIO.read(resource);

                if (image != null) {

                    return image;
                }
            }

        } catch (IOException e) {

            System.err.println(
                    "[CURTAIN] Resource error: " + resourcePath
            );
        }

        // FILE SYSTEM

        for (Path path : paths) {

            if (!java.nio.file.Files.isRegularFile(path)) {
                continue;
            }

            try {

                BufferedImage image =
                        ImageIO.read(path.toFile());

                if (image != null) {

                    return image;
                }

            } catch (IOException e) {

                System.err.println(
                        "[CURTAIN] File error: " + path
                );
            }
        }

        System.err.println(
                "[CURTAIN] Image not found: " + resourcePath
        );

        return null;
    }

    // CLEANUP

    @Override
    public void removeNotify() {

        animationTimer.stop();

        dragging = false;

        hovered = false;

        super.removeNotify();
    }
}
