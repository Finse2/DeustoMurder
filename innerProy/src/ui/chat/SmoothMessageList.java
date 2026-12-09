package ui.chat;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents the smooth message list.
 * Extends <code>JList&lt;T&gt;</code>.
 * @param <T> type parameter used by this declaration
 */
final class SmoothMessageList<T> extends JList<T> {
    /** Fade ms stored as <code>int</code>. */
    private static final int FADE_MS = 160;
    /** Scroll ms stored as <code>int</code>. */
    private static final int SCROLL_MS = 220;
    /** Bottom threshold stored as <code>int</code>. */
    private static final int BOTTOM_THRESHOLD = 28;

    /** Messages stored as <code>DefaultListModel&lt;T&gt;</code>. */
    private final DefaultListModel<T> messages;
    /** Arriving stored as <code>Map&lt;Integer, Long&gt;</code>. */
    private final Map<Integer, Long> arriving = new HashMap<>();
    /** Animation stored as <code>Timer</code>. */
    private final Timer animation = new Timer(16, e -> tick());
    /** Scroll bar stored as <code>JScrollBar</code>. */
    private JScrollBar scrollBar;
    /** Scrolling stored as <code>boolean</code>. */
    private boolean scrolling;
    /** Scroll from stored as <code>int</code>. */
    private int scrollFrom;
    /** Scroll started stored as <code>long</code>. */
    private long scrollStarted;

    /**
     * Creates a new <code>SmoothMessageList</code>.
     *
     * @param model model (<code>DefaultListModel&lt;T&gt;</code>)
     */
    SmoothMessageList(DefaultListModel<T> model) {
        super(model);
        messages = model;
    }

    /**
     * Performs the attach scroll pane operation.
     *
     * @param pane pane (<code>JScrollPane</code>)
     */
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

    /**
     * Performs the append message operation.
     *
     * @param message message (<code>T</code>)
     */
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

    /**
     * Returns the result of the near bottom operation.
     *
     * @return the result of the check
     */
    private boolean nearBottom() {
        return bottom() - scrollBar.getValue() <= BOTTOM_THRESHOLD;
    }

    /**
     * Returns the result of <code>Math.max</code>.
     *
     * @return the resulting <code>int</code> value
     */
    private int bottom() {
        return Math.max(scrollBar.getMinimum(),
                scrollBar.getMaximum() - scrollBar.getVisibleAmount());
    }

    /**
     * Performs the tick operation.
     */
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

    /**
     * Returns the result of the elapsed operation.
     *
     * @param now now (<code>long</code>)
     * @param start start (<code>long</code>)
     * @return the resulting <code>double</code> value
     */
    private static double elapsed(long now, long start) {
        return (now - start) / 1_000_000.0;
    }

    /**
     * Returns the result of the ease operation.
     *
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double ease(double t) {
        return 1 - Math.pow(1 - t, 3);
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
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

    /**
     * Cancels the animations.
     */
    void cancelAnimations() {
        animation.stop();
        scrolling = false;
        arriving.clear();
        repaint();
    }

    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        cancelAnimations();
        super.removeNotify();
    }
}
