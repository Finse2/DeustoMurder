// En esta clase ha colaborado ChatGPT.
package ui.investigation;

import game.investigation.MatchAnalytics.ActivityBin;
import javax.swing.*;
import javax.accessibility.AccessibleContext;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import static ui.investigation.WorkbenchTheme.*;

/**
 * Stacked activity bars, binned by recorded event order. Painting never mutates
 * the report and has no periodic repaint when the graph is idle.
 */
final class ActivityChart extends JComponent {
    private static final Color MOVE = new Color(111, 158, 167);
    private static final Color SUGGEST = new Color(211, 176, 115);
    private static final Color RESULT = new Color(186, 98, 115);
    private static final Color OTHER = new Color(103, 88, 98);
    private List<ActivityBin> bins = List.of();

    ActivityChart() {
        setOpaque(true);
        setBackground(INK);
        setPreferredSize(new Dimension(560, 225));
        setToolTipText("Recorded event activity");
        getAccessibleContext().setAccessibleName("Recorded event activity");
    }

    @Override public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {};
        return accessibleContext;
    }

    void setBins(List<ActivityBin> value) {
        bins = List.copyOf(value);
        getAccessibleContext().setAccessibleDescription(bins.size()
                + " groups of recorded events");
        repaint();
    }

    private record Plot(int x, int y, int width, int height, double step, int max) {}

    private Plot plot() {
        int width = Math.max(1, getWidth() - 58);
        int height = Math.max(1, getHeight() - 82);
        return new Plot(40, 35, width, height,
                width / (double) Math.max(1, bins.size()),
                Math.max(1, bins.stream().mapToInt(ActivityBin::total).max().orElse(1)));
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(INK);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(GOLD);
            g.setFont(TITLE.deriveFont(15f));
            g.drawString("INVESTIGATION ACTIVITY", 12, 21);
            if (bins.isEmpty()) {
                g.setColor(MUTED);
                g.setFont(BODY);
                g.drawString("No recorded events yet.", 14, 54);
                return;
            }
            if (getWidth() < 130 || getHeight() < 110) return;
            Plot p = plot();
            g.setFont(BODY.deriveFont(11f));
            for (int tick = 0; tick <= 4; tick++) {
                int value = (int) Math.round(p.max() * tick / 4.0);
                int y = p.y() + p.height() - (int) Math.round(value * p.height() / (double) p.max());
                g.setColor(EDGE.darker());
                g.drawLine(p.x(), y, p.x() + p.width(), y);
                g.setColor(MUTED);
                g.drawString(Integer.toString(value), 7, y + 4);
            }
            int barWidth = Math.max(1, (int) Math.floor(p.step() * .76));
            for (int i = 0; i < bins.size(); i++) {
                ActivityBin bin = bins.get(i);
                int x = p.x() + (int) Math.round(i * p.step() + (p.step() - barWidth) / 2);
                int cumulative = 0;
                cumulative = segment(g, p, x, barWidth, cumulative, bin.other(), OTHER);
                cumulative = segment(g, p, x, barWidth, cumulative, bin.moves(), MOVE);
                cumulative = segment(g, p, x, barWidth, cumulative, bin.suggestions(), SUGGEST);
                segment(g, p, x, barWidth, cumulative, bin.results(), RESULT);
            }
            g.setColor(MUTED);
            g.drawString("#" + bins.getFirst().first(), p.x(), p.y() + p.height() + 15);
            String end = "#" + bins.getLast().last();
            g.drawString(end, p.x() + p.width() - g.getFontMetrics().stringWidth(end),
                    p.y() + p.height() + 15);
            legend(g, p.y() + p.height() + 34);
        } finally {
            g.dispose();
        }
    }

    private static int segment(Graphics2D g, Plot p, int x, int width, int previous,
                               int count, Color color) {
        if (count == 0) return previous;
        int next = previous + count;
        int bottom = p.y() + p.height() - (int) Math.round(previous * p.height() / (double) p.max());
        int top = p.y() + p.height() - (int) Math.round(next * p.height() / (double) p.max());
        g.setColor(color);
        g.fillRect(x, top, width, Math.max(0, bottom - top));
        return next;
    }

    private void legend(Graphics2D g, int y) {
        Color[] colors = {MOVE, SUGGEST, RESULT, OTHER};
        String[] names = {"Moves", "Suggestions", "Verdicts", "Other"};
        int x = 12;
        for (int i = 0; i < names.length; i++) {
            g.setColor(colors[i]);
            g.fill(new RoundRectangle2D.Double(x, y - 10, 10, 10, 3, 3));
            g.setColor(TEXT);
            g.drawString(names[i], x + 15, y);
            x += g.getFontMetrics().stringWidth(names[i]) + 31;
        }
    }

    @Override public String getToolTipText(MouseEvent event) {
        Plot p = plot();
        if (bins.isEmpty() || event.getX() < p.x() || event.getX() >= p.x() + p.width()
                || event.getY() < p.y() || event.getY() >= p.y() + p.height())
            return "Activity grouped by recording sequence";
        int index = Math.min(bins.size() - 1, (int) ((event.getX() - p.x()) / p.step()));
        ActivityBin bin = bins.get(index);
        return "#" + bin.first() + "–" + bin.last() + ": " + bin.moves()
                + " moves, " + bin.suggestions() + " suggestions, "
                + bin.results() + " verdicts, " + bin.other() + " other";
    }
}
