package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.awt.geom.Rectangle2D;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;

public final class NoirTextField extends JTextField {
    private double focusProgress;
    private long typingStartedAt;
    private static final long GLOW_DURATION = 500_000_000L;
    private final Timer focusTimer = new Timer(16, e -> updateAnimation());

    public NoirTextField(String text) {
        super(text);
        setFont(new Font("Georgia", Font.PLAIN, 13));
        setBackground(NoirTheme.BACKGROUND);
        setForeground(NoirTheme.TEXT);
        setCaretColor(NoirTheme.GOLD);
        int blinkRate = getCaret().getBlinkRate();
        setCaret(new GlowCaret());
        getCaret().setBlinkRate(blinkRate > 0 ? blinkRate : 500);
        getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { pulseCaret(); }
            public void removeUpdate(DocumentEvent e) { pulseCaret(); }
            public void changedUpdate(DocumentEvent e) { pulseCaret(); }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                focusTimer.stop();
                typingStartedAt = 0;
                focusProgress = 0;
            }
        });
        setSelectionColor(NoirTheme.DARK_CRIMSON);
        setSelectedTextColor(NoirTheme.TEXT);
        setPreferredSize(new Dimension(240, 38));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(NoirTheme.BORDER),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { startAnimation(); }
            @Override public void focusLost(FocusEvent e) { startAnimation(); }
        });
    }

    private void pulseCaret() {
        if (!isShowing() || !hasFocus()) return;
        typingStartedAt = System.nanoTime();
        focusTimer.start();
        repaint();
    }

    private double typingGlow() {
        if (typingStartedAt == 0) return 0;
        double p = Math.min(1, (System.nanoTime() - typingStartedAt) / (double) GLOW_DURATION);
        return (1 - p) * (1 - p);
    }

    private void startAnimation() {
        if (!hasFocus()) typingStartedAt = 0;
        if (isShowing()) focusTimer.start();
        else {
            focusProgress = hasFocus() ? 1.0 : 0.0;
            focusTimer.stop();
            repaint();
        }
    }

    private void updateAnimation() {
        double target = hasFocus() ? 1.0 : 0.0;
        focusProgress += (target - focusProgress) * 0.22;
        if (!isShowing() || Math.abs(target - focusProgress) < 0.005) {
            focusProgress = target;
            if (!isShowing() || typingGlow() <= 0) focusTimer.stop();
        }
        repaint();
    }

    @Override protected void paintBorder(Graphics g) {
        super.paintBorder(g);
        if (getWidth() < 3 || getHeight() < 3) return;
        Graphics2D g2 = (Graphics2D) g.create();
        Color a = NoirTheme.BORDER, b = NoirTheme.GOLD;
        g2.setColor(new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * focusProgress),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * focusProgress),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * focusProgress)));
        g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
        int width = (int) ((getWidth() - 2) * focusProgress);
        g2.setColor(NoirTheme.GOLD);
        g2.fillRect((getWidth() - width) / 2, getHeight() - 3, width, 2);
        g2.dispose();
    }

    private final class GlowCaret extends DefaultCaret {
        @Override public void paint(Graphics graphics) {
            if (!isVisible() || !hasFocus() || !isEnabled() || !isEditable()) return;
            Rectangle2D location;
            try {
                location = modelToView2D(getDot());
            } catch (BadLocationException e) {
                return;
            }
            if (location == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                Insets in = getInsets();
                g.clipRect(in.left, in.top, Math.max(0, NoirTextField.this.getWidth() - in.left - in.right + 1),
                        Math.max(0, NoirTextField.this.getHeight() - in.top - in.bottom));
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double cx = location.getX();
                double cy = location.getY() + 1;
                double h = Math.max(1, location.getHeight() - 2);
                double glow = typingGlow();
                Color gold = NoirTheme.GOLD;
                for (int i = 3; i >= 1; i--) {
                    g.setColor(new Color(gold.getRed(), gold.getGreen(), gold.getBlue(),
                            (int) (12 + 19 * glow + (3 - i) * 7)));
                    g.fill(new Rectangle2D.Double(cx - i, cy, 2 * i + 1, h));
                }
                g.setColor(new Color(255, 224, 171));
                g.fill(new Rectangle2D.Double(cx, cy, 1.8, h));
            } finally { g.dispose(); }
        }

        @Override protected synchronized void damage(Rectangle r) {
            if (r == null) return;
            x = r.x - 4;
            y = r.y;
            width = 10;
            height = r.height;
            repaint();
        }
    }

    @Override public void removeNotify() {
        focusTimer.stop();
        focusProgress = 0.0;
        typingStartedAt = 0;
        super.removeNotify();
    }
}
