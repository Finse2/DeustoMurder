package ui.noir;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.util.Objects;

/**
 * Represents the noir emoji picker.
 * Extends <code>JPopupMenu</code>.
 */
public final class NoirEmojiPicker extends JPopupMenu {
    /** Faces stored as <code>String[]</code>. */
    private static final String[] FACES = {
            "😀", "😂", "🤣", "😊", "😉",
            "😎", "🤔", "🤨", "😏", "😮",
            "😱", "😡", "😭", "🙄", "🤫",
            "🤯", "😴", "😈", "🥸", "🧐"
    };
    /** Investigation stored as <code>String[]</code>. */
    private static final String[] INVESTIGATION = {
            "🕵️", "🔍", "🔎", "🗝️", "🔐",
            "📜", "📁", "📌", "👣", "👀",
            "💀", "🕯️", "⏳", "⚠️", "🎲",
            "🧩", "🏛️", "🔦", "❓", "❗"
    };
    /** Reactions stored as <code>String[]</code>. */
    private static final String[] REACTIONS = {
            "👍", "👎", "👏", "🙌", "🤝",
            "💪", "🔥", "❤️", "💯", "✅",
            "❌", "🎉", "🏆", "👋", "🤞",
            "✌️", "👊", "💡", "⭐", "💬"
    };
    /** Target stored as <code>JTextComponent</code>. */
    private final JTextComponent target;
    /** Emoji grid stored as <code>JPanel</code>. */
    private final JPanel emojiGrid = new JPanel(new GridLayout(0, 5, 4, 4));

    /**
     * Creates a new <code>NoirEmojiPicker</code>.
     *
     * @param target target (<code>JTextComponent</code>)
     */
    public NoirEmojiPicker(JTextComponent target) {
        this.target = Objects.requireNonNull(target);
        setBackground(NoirTheme.BACKGROUND);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(NoirTheme.GOLD),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setOpaque(false);
        JLabel title = new JLabel("SELECT EMOJI");
        title.setFont(NoirTheme.SUBTITLE_FONT);
        title.setForeground(NoirTheme.GOLD);
        root.add(title, BorderLayout.NORTH);
        JPanel categories = new JPanel(new GridLayout(1, 3, 4, 0));
        categories.setOpaque(false);
        categories.add(createCategoryButton("Faces", FACES));
        categories.add(createCategoryButton("Investigation", INVESTIGATION));
        categories.add(createCategoryButton("Reactions", REACTIONS));
        emojiGrid.setOpaque(false);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setOpaque(false);
        content.add(categories, BorderLayout.NORTH);
        content.add(emojiGrid, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        add(root);
        showCategory(FACES);
    }

    /**
     * Creates the category button.
     *
     * @param title title (<code>String</code>)
     * @param emojis emojis (<code>String[]</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createCategoryButton(String title, String[] emojis) {
        JButton button = new JButton(title);
        button.setFont(NoirTheme.BODY_FONT);
        button.setForeground(NoirTheme.TEXT);
        button.setBackground(NoirTheme.SURFACE);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createLineBorder(NoirTheme.INNER_BORDER));
        button.setPreferredSize(new Dimension(82, 28));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(event -> showCategory(emojis));
        return button;
    }

    /**
     * Shows the category.
     *
     * @param emojis emojis (<code>String[]</code>)
     */
    private void showCategory(String[] emojis) {
        emojiGrid.removeAll();
        for (String emoji : emojis) {
            emojiGrid.add(createEmojiButton(emoji));
        }
        emojiGrid.revalidate();
        emojiGrid.repaint();
    }

    /**
     * Creates the emoji button.
     *
     * @param emoji emoji (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createEmojiButton(String emoji) {
        ImageIcon icon = NoirEmojiManager.getIcon(emoji, 30);
        JButton button = new JButton() {
            private double hover;
            private double scale = 1.0;
            private final Timer timer = new Timer(16, e -> animate());
            {
                getModel().addChangeListener(e -> {
                    if (isShowing() && !timer.isRunning()) timer.start();
                });
            }

            private void animate() {
                if (!isShowing()) {
                    timer.stop();
                    hover = 0;
                    scale = 1;
                    return;
                }
                double h = isEnabled() && getModel().isRollover() ? 1 : 0;
                double s = isEnabled() && getModel().isPressed() && getModel().isArmed()
                        ? 0.94 : 1 + 0.18 * h;
                hover += (h - hover) * 0.28;
                scale += (s - scale) * 0.28;
                if (Math.abs(h - hover) < 0.005 && Math.abs(s - scale) < 0.005) {
                    hover = h;
                    scale = s;
                    timer.stop();
                }
                repaint();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    int w = getWidth(), h = getHeight();
                    if (w <= 1 || h <= 1) return;
                    g2.setColor(blend(NoirTheme.SURFACE, NoirTheme.HOVER, hover));
                    g2.fillRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(blend(NoirTheme.INNER_BORDER, NoirTheme.GOLD, hover));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.translate(w / 2.0, h / 2.0);
                    g2.scale(scale, scale);
                    if (icon != null) {
                        icon.paintIcon(this, g2, -icon.getIconWidth() / 2, -icon.getIconHeight() / 2);
                    } else {
                        g2.setFont(getFont());
                        g2.setColor(getForeground());
                        FontMetrics fm = g2.getFontMetrics();
                        g2.drawString(emoji, -fm.stringWidth(emoji) / 2f, (fm.getAscent() - fm.getDescent()) / 2f);
                    }
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public void removeNotify() {
                timer.stop();
                hover = 0;
                scale = 1;
                super.removeNotify();
            }
        };
        if (icon != null) button.setIcon(icon);
        else {
            button.setText(emoji);
            button.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 22));
        }
        button.setToolTipText(emoji);
        button.getAccessibleContext().setAccessibleName(emoji);
        button.setBackground(NoirTheme.SURFACE);
        button.setForeground(NoirTheme.TEXT);
        button.setPreferredSize(new Dimension(46, 46));
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(event -> {
            target.replaceSelection(emoji);
            setVisible(false);
            target.requestFocusInWindow();
        });
        return button;
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param a a (<code>Color</code>)
     * @param b b (<code>Color</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
