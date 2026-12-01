package ui.chat;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.Map;

final class SmoothMessageList<T> extends JList<T> {
    private static final int FADE_MS = 160;
    private static final int SCROLL_MS = 220;
    private static final int BOTTOM_THRESHOLD = 28;

    private final DefaultListModel<T> messages;
    private final Map<Integer, Long> arriving = new HashMap<>();
    private final Timer animation = new Timer(16, e -> tick());
    private JScrollBar scrollBar;
    private boolean scrolling;
    private int scrollFrom;
    private long scrollStarted;

    SmoothMessageList(DefaultListModel<T> model) {
        super(model);
        messages = model;
    }

    void attachScrollPane(JScrollPane pane) {
        scrollBar = pane.getVerticalScrollBar();
        pane.addMouseWheelListener(e -> scrolling = false);
        scrollBar.addAdjustmentListener(e -> {
            if (e.getValueIsAdjusting()) scrolling = false;
        });
        MouseAdapter manual = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                scrolling = false;
            }
        };
        scrollBar.addMouseListener(manual);
        for (Component child : scrollBar.getComponents()) {
            child.addMouseListener(manual);
        }
    }

    void appendMessage(T message) {
        boolean visible = isShowing();
        boolean follow = visible && scrollBar != null
                && !scrollBar.getValueIsAdjusting()
                && (scrolling || messages.isEmpty() || nearBottom());
        int oldScroll = follow ? scrollBar.getValue() : 0;
        int index = messages.size();
        messages.addElement(message);
        if (!visible) return;
        long now = System.nanoTime();
        arriving.put(index, now);
        if (follow) {
            scrollFrom = oldScroll;
            scrollStarted = now;
            scrolling = true;
        }
        animation.start();
        repaint();
    }

    private boolean nearBottom() {
        return bottom() - scrollBar.getValue() <= BOTTOM_THRESHOLD;
    }

    private int bottom() {
        return Math.max(scrollBar.getMinimum(),
                scrollBar.getMaximum() - scrollBar.getVisibleAmount());
    }

    private void tick() {
        if (!isShowing()) {
            cancelAnimations();
            return;
        }
        long now = System.nanoTime();
        arriving.entrySet().removeIf(entry ->
                elapsed(now, entry.getValue()) >= FADE_MS);
        if (scrolling && scrollBar != null) {
            if (scrollBar.getValueIsAdjusting()) {
                scrolling = false;
            } else {
                double t = Math.min(1, elapsed(now, scrollStarted) / SCROLL_MS);
                double eased = ease(t);
                int target = bottom();
                scrollBar.setValue((int) Math.round(
                        scrollFrom + (target - scrollFrom) * eased));
                if (t >= 1) scrolling = false;
            }
        }
        repaint();
        if (!scrolling && arriving.isEmpty()) animation.stop();
    }

    private static double elapsed(long now, long start) {
        return (now - start) / 1_000_000.0;
    }

    private static double ease(double t) {
        return 1 - Math.pow(1 - t, 3);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (arriving.isEmpty()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            long now = System.nanoTime();
            g.setColor(getBackground());
            for (Map.Entry<Integer, Long> entry : arriving.entrySet()) {
                int index = entry.getKey();
                if (index >= messages.size()) continue;
                Rectangle cell = getCellBounds(index, index);
                if (cell == null || !g.hitClip(cell.x, cell.y, cell.width, cell.height)) continue;
                double t = Math.min(1, elapsed(now, entry.getValue()) / FADE_MS);
                float opacity = (float) (0.30 * (1 - ease(t)));
                g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                g.fillRect(cell.x, cell.y, cell.width, cell.height);
            }
        } finally {
            g.dispose();
        }
    }

    void cancelAnimations() {
        animation.stop();
        scrolling = false;
        arriving.clear();
        repaint();
    }

    @Override
    public void removeNotify() {
        cancelAnimations();
        super.removeNotify();
    }
}
