package ui.noir;

import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

public class NoirComboBox<T> extends JComboBox<T> {
    private static final Font COMBO_FONT = new Font("Georgia", Font.BOLD, 12);

    public NoirComboBox(T[] items) {
        super(items);
        initialize();
    }

    public NoirComboBox(ComboBoxModel<T> model) {
        super(model);
        initialize();
    }

    public NoirComboBox() {
        super();
        initialize();
    }

    private void initialize() {
        setFont(COMBO_FONT);
        setForeground(NoirTheme.TEXT);
        setBackground(NoirTheme.BACKGROUND);
        setOpaque(false);
        setPreferredSize(new Dimension(180, 34));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setUI(new NoirComboBoxUI());
        setRenderer(new NoirComboRenderer<>());
        setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 5));
    }

    private static final class NoirComboBoxUI extends BasicComboBoxUI {
        private static final int ARROW_DURATION_MS = 260;
        private double rotation, startRotation, targetRotation;
        private long animationStart;
        private boolean hovered;
        private double glow;
        private final MouseAdapter hoverListener = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                hovered = true;
                arrowTimer.start();
            }
            @Override public void mouseExited(MouseEvent e) {
                hovered = comboBox.contains(SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), comboBox));
                arrowTimer.start();
            }
        };
        private final FocusAdapter focusListener = new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { arrowTimer.start(); }
            @Override public void focusLost(FocusEvent e) { arrowTimer.start(); }
        };
        private final Timer arrowTimer = new Timer(16, e -> updateArrow());
        private final PopupMenuListener arrowListener = new PopupMenuListener() {
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) { animateArrow(1); }
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { animateArrow(0); }
            public void popupMenuCanceled(PopupMenuEvent e) { animateArrow(0); }
        };

        @Override
        protected void installListeners() {
            super.installListeners();
            comboBox.addPopupMenuListener(arrowListener);
            comboBox.addMouseListener(hoverListener);
            comboBox.addFocusListener(focusListener);
        }

        @Override
        protected void uninstallListeners() {
            arrowTimer.stop();
            comboBox.removePopupMenuListener(arrowListener);
            comboBox.removeMouseListener(hoverListener);
            comboBox.removeFocusListener(focusListener);
            if (arrowButton != null) arrowButton.removeMouseListener(hoverListener);
            super.uninstallListeners();
        }

        private void animateArrow(double target) {
            if (targetRotation == target && (arrowTimer.isRunning() || rotation == target)) return;
            startRotation = rotation;
            targetRotation = target;
            animationStart = System.nanoTime();
            arrowTimer.restart();
        }

        private void updateArrow() {
            double targetGlow = comboBox.isEnabled() && (hovered || comboBox.hasFocus() || targetRotation > 0) ? 1 : 0;
            if (!comboBox.isShowing()) {
                rotation = targetRotation = 0;
                hovered = false;
                glow = 0;
                arrowTimer.stop();
                return;
            }
            double t = Math.min(1.0, Math.max(0.0, (System.nanoTime() - animationStart) / (ARROW_DURATION_MS * 1_000_000.0)));
            double eased = t * t * (3 - 2 * t);
            rotation = startRotation + (targetRotation - startRotation) * eased;
            glow += (targetGlow - glow) * 0.22;
            if (Math.abs(targetGlow - glow) < 0.005) glow = targetGlow;
            comboBox.repaint();
            if (t >= 1.0 && glow == targetGlow) arrowTimer.stop();
        }

        @Override
        public void paint(Graphics graphics, JComponent component) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            try {
                int w = component.getWidth(), h = component.getHeight();
                if (w < 4 || h < 4) return;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double light = comboBox.isEnabled() ? glow : 0;
                double open = comboBox.isEnabled() ? rotation : 0;
                Shape shape = new RoundRectangle2D.Double(1, 1, w - 3, h - 3, 10, 10);
                Color top = mix(NoirTheme.BACKGROUND, NoirTheme.PANEL, 0.35 + light * 0.35);
                Color bottom = mix(NoirTheme.BACKGROUND, NoirTheme.DARK_CRIMSON, open * 0.30);
                g2.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
                g2.fill(shape);
                super.paint(g2, component);
                g2.setColor(mix(NoirTheme.BORDER, NoirTheme.GOLD, light));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(shape);
                if (open > 0.001) {
                    g2.setColor(new Color(NoirTheme.GOLD.getRed(), NoirTheme.GOLD.getGreen(), NoirTheme.GOLD.getBlue(), (int) (200 * open)));
                    g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int half = (int) ((w - 20) * 0.5 * open);
                    g2.drawLine(w / 2 - half, h - 3, w / 2 + half, h - 3);
                }
            } finally {
                g2.dispose();
            }
        }

        private static Color mix(Color from, Color to, double amount) {
            amount = Math.max(0, Math.min(1, amount));
            return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
                    (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                    (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
        }

        @Override
        protected JButton createArrowButton() {
            JButton arrow = new JButton() {
                @Override
                protected void paintComponent(Graphics graphics) {
                    Graphics2D g2 = (Graphics2D) graphics.create();
                    try {
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int x = getWidth() / 2;
                        int y = getHeight() / 2;
                        double open = comboBox.isEnabled() ? rotation : 0;
                        double light = comboBox.isEnabled() ? glow : 0;
                        int size = Math.max(0, Math.min(getWidth() - 6, getHeight() - 6));
                        g2.setColor(mix(NoirTheme.PANEL, NoirTheme.DARK_CRIMSON, open * 0.65));
                        g2.fillRoundRect(x - size / 2, y - size / 2, size, size, 8, 8);
                        g2.setColor(mix(NoirTheme.BORDER, NoirTheme.GOLD, light * 0.8));
                        g2.drawRoundRect(x - size / 2, y - size / 2, Math.max(0, size - 1), Math.max(0, size - 1), 8, 8);
                        g2.setColor(comboBox.isEnabled() ? mix(NoirTheme.GOLD, NoirTheme.TEXT, open * 0.4) : NoirTheme.SECONDARY_TEXT);
                        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        double dy = 2.8 * (1 - 2 * open);
                        double dx = 4.5 + Math.sin(Math.PI * open) * 1.5;
                        Path2D chevron = new Path2D.Double();
                        chevron.moveTo(x - dx, y - dy);
                        chevron.lineTo(x, y + dy);
                        chevron.lineTo(x + dx, y - dy);
                        g2.draw(chevron);
                    } finally {
                        g2.dispose();
                    }
                }
            };
            arrow.setOpaque(false);
            arrow.setContentAreaFilled(false);
            arrow.setBorderPainted(false);
            arrow.setFocusPainted(false);
            arrow.setRolloverEnabled(true);
            arrow.addMouseListener(hoverListener);
            arrow.setPreferredSize(new Dimension(26, 30));
            arrow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return arrow;
        }

        @Override
        public void paintCurrentValueBackground(Graphics graphics, Rectangle bounds, boolean hasFocus) {
            // The animated background is painted by paint().
        }

        @Override
        protected ComboPopup createPopup() {
            BasicComboPopup popup = new BasicComboPopup(comboBox) {
                @Override
                protected JScrollPane createScroller() {
                    JScrollPane scrollPane = super.createScroller();
                    scrollPane.setBorder(null);
                    scrollPane.setBackground(NoirTheme.PANEL);
                    scrollPane.getViewport().setBackground(NoirTheme.PANEL);
                    scrollPane.getVerticalScrollBar().setUI(new NoirScrollBarUI());
                    scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(8, 8));
                    return scrollPane;
                }
            };
            popup.setBackground(NoirTheme.PANEL);
            popup.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(NoirTheme.GOLD),
                    BorderFactory.createEmptyBorder(4, 4, 4, 4)));
            popup.getList().setBackground(NoirTheme.PANEL);
            popup.getList().setForeground(NoirTheme.TEXT);
            popup.getList().setSelectionBackground(NoirTheme.DARK_CRIMSON);
            popup.getList().setSelectionForeground(NoirTheme.TEXT);
            return popup;
        }
    }

    private static final class NoirComboRenderer<T> extends JPanel implements ListCellRenderer<T> {
        private final JLabel textLabel = new JLabel();
        private boolean selected;
        private boolean popupRow;

        private NoirComboRenderer() {
            setLayout(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
            textLabel.setFont(COMBO_FONT);
            textLabel.setForeground(NoirTheme.TEXT);
            add(textLabel, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends T> list, T value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            selected = isSelected;
            popupRow = index >= 0;
            textLabel.setText(value == null ? "" : value.toString());
            textLabel.setForeground(list.isEnabled() ? NoirTheme.TEXT : NoirTheme.SECONDARY_TEXT);
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (popupRow && selected) {
                    g2.setColor(NoirTheme.DARK_CRIMSON);
                    g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 8, 8);
                    g2.setColor(NoirTheme.GOLD);
                    g2.fillRoundRect(1, 5, 3, Math.max(0, getHeight() - 10), 3, 3);
                } else if (popupRow) {
                    g2.setColor(NoirTheme.PANEL);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
            } finally {
                g2.dispose();
            }
        }
    }
}
