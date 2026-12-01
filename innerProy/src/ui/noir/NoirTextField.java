package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

public final class NoirTextField extends JTextField {
    private double focusProgress;
    private final Timer focusTimer = new Timer(16, e -> updateAnimation());

    public NoirTextField(String text) {
        super(text);
        setFont(new Font("Georgia", Font.PLAIN, 13));
        setBackground(NoirTheme.BACKGROUND);
        setForeground(NoirTheme.TEXT);
        setCaretColor(NoirTheme.GOLD);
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

    private void startAnimation() {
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
            focusTimer.stop();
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

    @Override public void removeNotify() {
        focusTimer.stop();
        focusProgress = 0.0;
        super.removeNotify();
    }
}
