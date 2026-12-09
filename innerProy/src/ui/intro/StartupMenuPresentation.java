package ui.intro;


import ui.noir.NoirFullscreenManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.logging.Logger;


/**
 * Represents the startup menu presentation.
 */
public final class StartupMenuPresentation {
    /** Log stored as <code>Logger</code>. */
    private static final Logger LOG = Logger.getLogger(StartupMenuPresentation.class.getName());
    /** Credits ID stored as <code>String</code>. */
    private static final String CREDITS_ID = "deusto.menu.credits";
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(202, 166, 112);
    /** Ivory stored as <code>Color</code>. */
    private static final Color IVORY = new Color(239, 222, 187);


    /**
     * Creates a new <code>StartupMenuPresentation</code>.
     */
    private StartupMenuPresentation() {}


    /**
     * Performs the install operation.
     *
     * @param menu menu (<code>JFrame</code>)
     */
    public static void install(JFrame menu) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Install menu presentation on the EDT");
        }
        installCredits(menu);
        if (!"false".equalsIgnoreCase(System.getProperty("deusto.intro.fullscreen", "true"))) {
            // Use the menu's existing fullscreen controller, including F11/Escape.
            // This changes only the main menu's mode to borderless fullscreen.
            menu.getRootPane().putClientProperty(NoirFullscreenManager.BORDERLESS_PROPERTY, Boolean.TRUE);
            Action toggle = menu.getRootPane().getActionMap().get("toggleFullscreen");
            Action exit = menu.getRootPane().getActionMap().get("exitFullscreen");
            if (toggle != null && exit != null && !exit.isEnabled()) {
                toggle.actionPerformed(new ActionEvent(menu, ActionEvent.ACTION_PERFORMED, "startupFullscreen"));
            } else if (toggle == null || exit == null) {
                LOG.warning("Menu fullscreen controls not found; keeping existing window mode.");
            }
        }
        menu.validate();
        menu.repaint();
    }


    /**
     * Performs the install credits operation.
     *
     * @param menu menu (<code>JFrame</code>)
     */
    private static void installCredits(JFrame menu) {
        Container root = menu.getContentPane();
        if (findNamed(root, CREDITS_ID) != null) return;


        JPanel footer = findFooter(root);
        if (footer == null) {
            Container background = findBackground(root);
            if (background != null && background.getLayout() instanceof BorderLayout) {
                Component south = region(background, BorderLayout.SOUTH);
                if (south instanceof JPanel panel) footer = panel;
                else if (south == null) {
                    footer = new JPanel(new BorderLayout());
                    footer.setOpaque(false);
                    footer.setBorder(BorderFactory.createEmptyBorder(0, 20, 12, 20));
                    background.add(footer, BorderLayout.SOUTH);
                }
            }
        }
        if (footer == null) {
            LOG.warning("Credits footer not found. Call StartupMenuPresentation.installCreditsIn(footer) when building MainScreen.");
            return;
        }
        installCreditsIn(footer);
    }


    /** Optional explicit integration for custom MainScreen layouts. */
    public static void installCreditsIn(JPanel footer) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Install menu credits on the EDT");
        }
        if (findNamed(footer, CREDITS_ID) != null) return;
        Credits credits = new Credits();
        if (footer.getLayout() instanceof BorderLayout) {
            Component center = region(footer, BorderLayout.CENTER);
            if (center == null) {
                footer.add(credits, BorderLayout.CENTER);
            } else {
                // Keep the existing footer content and give the credits their own row.
                footer.remove(center);
                JPanel stack = new JPanel(new BorderLayout(0, 2));
                stack.setOpaque(false);
                stack.add(center, BorderLayout.CENTER);
                stack.add(credits, BorderLayout.SOUTH);
                footer.add(stack, BorderLayout.CENTER);
            }
        } else if (footer.getLayout() instanceof GridBagLayout) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = GridBagConstraints.RELATIVE;
            c.gridwidth = GridBagConstraints.REMAINDER;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            footer.add(credits, c);
        } else if (footer.getLayout() instanceof BoxLayout || footer.getLayout() instanceof FlowLayout) {
            credits.setAlignmentX(Component.CENTER_ALIGNMENT);
            footer.add(credits);
        } else {
            // Preserve all existing components; use an explicit extra footer row.
            JPanel existing = new JPanel();
            existing.setOpaque(false);
            LayoutManager oldLayout = footer.getLayout();
            if (oldLayout == null) {
                LOG.warning("Credits require a managed footer layout.");
                return;
            }
            if (oldLayout instanceof GridLayout grid) {
                existing.setLayout(new GridLayout(grid.getRows(), grid.getColumns(), grid.getHgap(), grid.getVgap()));
                for (Component child : footer.getComponents()) existing.add(child);
                footer.setLayout(new BorderLayout());
                footer.add(existing, BorderLayout.CENTER);
                footer.add(credits, BorderLayout.SOUTH);
            } else {
                LOG.warning("Credits require a supported footer layout.");
                return;
            }
        }
        footer.revalidate();
        footer.repaint();
    }


    /**
     * Finds the footer.
     *
     * @param root root (<code>Container</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private static JPanel findFooter(Container root) {
        // Prefer a stable component name or both known footer labels.
        Component named = findNamed(root, "deusto.menu.footer");
        if (named instanceof JPanel panel) return panel;
        Component version = findLabel(root, "DEUSTO MURDER / V1.0");
        Component motto = findLabel(root, "EVERYONE IS A SUSPECT");
        if (version != null && motto != null) {
            for (Container p = version.getParent(); p != null && p != root; p = p.getParent()) {
                if (p instanceof JPanel panel && SwingUtilities.isDescendingFrom(motto, panel)) return panel;
            }
        }
        // A wrapper or a different root layout must not prevent detection.
        Container background = findBackground(root);
        if (background != null) {
            Component south = region(background, BorderLayout.SOUTH);
            if (south instanceof JPanel panel) return panel;
        }
        Component anchor = motto != null ? motto : version;
        if (anchor != null && anchor.getParent() instanceof JPanel panel && panel != root) return panel;
        return null;
    }


    /**
     * Finds the background.
     *
     * @param component component (<code>Component</code>)
     * @return the resulting <code>Container</code> value
     */
    private static Container findBackground(Component component) {
        if (component instanceof Container c) {
            for (Class<?> type = c.getClass(); type != null; type = type.getSuperclass()) {
                if ("AnimatedBackGround".equals(type.getSimpleName())) return c;
            }
            for (Component child : c.getComponents()) {
                Container result = findBackground(child);
                if (result != null) return result;
            }
        }
        return null;
    }


    /**
     * Finds the named.
     *
     * @param component component (<code>Component</code>)
     * @param name name (<code>String</code>)
     * @return the resulting <code>Component</code> value
     */
    private static Component findNamed(Component component, String name) {
        if (name.equals(component.getName())) return component;
        if (component instanceof Container c) {
            for (Component child : c.getComponents()) {
                Component found = findNamed(child, name);
                if (found != null) return found;
            }
        }
        return null;
    }


    /**
     * Finds the label.
     *
     * @param component component (<code>Component</code>)
     * @param text text (<code>String</code>)
     * @return the resulting <code>Component</code> value
     */
    private static Component findLabel(Component component, String text) {
        if (component instanceof JLabel label && label.getText() != null) {
            String normalized = label.getText().replaceAll("\\s+", " ").trim();
            if (normalized.equalsIgnoreCase(text)) return label;
        }
        if (component instanceof Container c) {
            for (Component child : c.getComponents()) {
                Component found = findLabel(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }


    /**
     * Returns the result of the region operation.
     *
     * @param parent parent (<code>Container</code>)
     * @param position position (<code>String</code>)
     * @return the resulting <code>Component</code> value
     */
    private static Component region(Container parent, String position) {
        return parent.getLayout() instanceof BorderLayout layout
                ? layout.getLayoutComponent(parent, position) : null;
    }


    /**
     * Represents the credits.
     * Extends <code>JComponent</code>.
     */
    static final class Credits extends JComponent {
        /** Caption stored as <code>Font</code>. */
        private static final Font CAPTION = new Font(Font.MONOSPACED, Font.PLAIN, 10);
        /** Names stored as <code>Font</code>. */
        private static final Font NAMES = new Font("Georgia", Font.PLAIN, 15);
        /** Degree stored as <code>Font</code>. */
        private static final Font DEGREE = new Font("Arial", Font.PLAIN, 11);
        /** Title stored as <code>String</code>. */
        private static final String TITLE = "CREATED BY";
        /** Team stored as <code>String</code>. */
        private static final String TEAM = "David  ·  Andrada  ·  Luka  ·  Antal";
        /** Course stored as <code>String</code>. */
        private static final String COURSE = "University of Deusto  ·  Data Science & AI";
        /**
         * Creates a new <code>Credits</code>.
         */
        Credits() {
            setName(CREDITS_ID);
            setOpaque(false);
            setPreferredSize(new Dimension(340, 66));
            setMinimumSize(new Dimension(180, 66));
            setToolTipText("A project by David, Andrada, Luka and Antal — Data Science and Artificial Intelligence, University of Deusto");
        }
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override public void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                int w = getWidth(), h = getHeight();
                if (w < 20 || h < 20) return;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int max = Math.min(w - 8, 400), x = w / 2;
                g.setPaint(new GradientPaint(0, 0, new Color(9, 6, 9, 175), 0, h, new Color(9, 6, 9, 70)));
                g.fillRoundRect(x - max / 2, 1, max, h - 2, 10, 10);
                g.setColor(new Color(202, 166, 112, 115));
                int line = Math.min(max / 2 - 7, 137);
                g.drawLine(x - line, 9, x - 5, 9);
                g.drawLine(x + 5, 9, x + line, 9);
                g.fillPolygon(new int[]{x, x + 3, x, x - 3}, new int[]{6, 9, 12, 9}, 4);
                draw(g, TITLE, CAPTION, GOLD, x, 24, max - 10);
                draw(g, TEAM, NAMES, IVORY, x, 42, max - 10);
                draw(g, COURSE, DEGREE, GOLD, x, 57, max - 10);
            } finally { g.dispose(); }
        }
        /**
         * Draws the value or state handled by this method.
         *
         * @param g graphics context used for rendering
         * @param value value (<code>String</code>)
         * @param font font (<code>Font</code>)
         * @param color color (<code>Color</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param width width (<code>int</code>)
         */
        private static void draw(Graphics2D g, String value, Font font, Color color, int x, int y, int width) {
            if (width <= 0) return;
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            if (fm.stringWidth(value) > width) {
                float size = font.getSize2D() * width / fm.stringWidth(value);
                g.setFont(font.deriveFont(Math.max(8f, size)));
                fm = g.getFontMetrics();
            }
            Shape clip = g.getClip();
            g.clipRect(x - width / 2, 0, width, y + 3);
            g.setColor(new Color(0, 0, 0, 200));
            int left = x - fm.stringWidth(value) / 2;
            g.drawString(value, left + 1, y + 1);
            g.setColor(color);
            g.drawString(value, left, y);
            g.setClip(clip);
        }
    }
}
