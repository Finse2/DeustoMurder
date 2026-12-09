package ui.match.inGameScreen;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Time-based card-back-only animation, with localized repaints. */
final class OpeningDealOverlay extends JComponent {
    private static final int STEP = 95, FLIGHT = 420, INTRO = 180;
    private static final Font LABEL_FONT = new Font("Georgia", Font.BOLD, 13);
    private static final Color LABEL_BG = new Color(23, 18, 19, 220);
    private static final Logger LOG = Logger.getLogger(OpeningDealOverlay.class.getName());
    private final JLayeredPane layer;
    private final Supplier<Point> source, envelope, publicTarget;
    private final IntFunction<Point> playerTarget;
    private final List<Flight> flights;
    private final Runnable finished;
    private final TableEnvelope tableEnvelope;
    private final Timer timer;
    private long started;
    private boolean ended;
    private List<Sprite> frame = List.of();
    private Rectangle previousDamage;
    private record Flight(int kind, int playerId) {}
    private record Sprite(double x, double y, double scale, double angle) {}

    OpeningDealOverlay(JLayeredPane layer, List<Integer> players, int cardsPerPlayer, int publicCount,
                       Supplier<Point> source, Supplier<Point> envelope, Supplier<Point> publicTarget,
                       IntFunction<Point> playerTarget, TableEnvelope tableEnvelope, Runnable finished) {
        this.layer = layer; this.source = source; this.envelope = envelope;
        this.publicTarget = publicTarget; this.playerTarget = playerTarget;
        this.tableEnvelope = tableEnvelope; this.finished = finished;
        List<Flight> list = new ArrayList<>();
        for (int i = 0; i < 3; i++) list.add(new Flight(0, 0));
        for (int round = 0; round < cardsPerPlayer; round++)
            for (int id : players) list.add(new Flight(1, id));
        for (int i = 0; i < publicCount; i++) list.add(new Flight(2, 0));
        flights = List.copyOf(list);
        setOpaque(false); setFocusable(false); setName("table.openingDeal");
        timer = TableAnimationTiming.timer(e -> tick());
    }

    void start() {
        if (ended || started != 0) return;
        setBounds(0, 0, layer.getWidth(), layer.getHeight());
        layer.add(this, Integer.valueOf(250));
        tableEnvelope.setOpening(1);
        started = System.nanoTime();
        updateFrame(0);
        timer.start();
        repaint();
    }

    private void tick() {
        if (ended) return;
        try {
            double t = (System.nanoTime() - started) / 1_000_000.0;
            if (!layer.isShowing() || t >= INTRO + flights.size() * STEP + FLIGHT) {
                cancel(); return;
            }
            boolean resized = getWidth() != layer.getWidth() || getHeight() != layer.getHeight();
            if (resized) setBounds(0, 0, layer.getWidth(), layer.getHeight());
            double closing = Math.max(0, Math.min(1, (t - (INTRO + 2 * STEP + FLIGHT)) / 230.0));
            tableEnvelope.setOpening(1 - closing);
            updateFrame(t);
            if (resized) repaint();
        } catch (RuntimeException failure) {
            LOG.log(Level.WARNING, "Skipping failed opening deal presentation", failure);
            cancel();
        }
    }

    void cancel() {
        if (ended) return;
        ended = true; timer.stop(); tableEnvelope.setOpening(0);
        frame = List.of(); previousDamage = null;
        layer.remove(this); layer.repaint(); finished.run();
    }

    @Override public boolean contains(int x, int y) { return false; }

    private Point inside(Point p) {
        int mx = Math.min(32, getWidth() / 2), my = Math.min(40, getHeight() / 2);
        if (p == null) return new Point(getWidth() / 2, getHeight() / 2);
        return new Point(Math.max(mx, Math.min(getWidth() - mx, p.x)),
                Math.max(my, Math.min(getHeight() - my, p.y)));
    }

    /** Sample the animation once per pulse. Painting never queries the game or clock. */
    private void updateFrame(double t) {
        Point from = inside(source.get());
        int launched = Math.max(0, Math.min(flights.size(), (int)Math.floor((t - INTRO) / STEP) + 1));
        List<Sprite> next = new ArrayList<>(8);
        for (int i = Math.min(3, flights.size() - launched) - 1; i >= 0; i--)
            next.add(new Sprite(from.x + i * 2, from.y + i * 2, .68, -.08));
        int first = Math.max(0, (int)Math.ceil((t - INTRO - FLIGHT) / STEP));
        for (int i = first; i < launched; i++) {
            double f = (t - INTRO - i * STEP) / FLIGHT;
            if (f < 0 || f > 1) continue;
            Flight flight = flights.get(i);
            Point to = inside(switch (flight.kind()) {
                case 0 -> envelope.get(); case 1 -> playerTarget.apply(flight.playerId());
                default -> publicTarget.get();
            });
            double eased = f * f * (3 - 2 * f), arc = Math.sin(Math.PI * f);
            next.add(new Sprite(from.x + (to.x - from.x) * eased,
                    from.y + (to.y - from.y) * eased - arc * 30,
                    .68 + .14 * arc, (i % 2 == 0 ? 1 : -1) * .35 * arc));
        }
        if (next.equals(frame)) return;
        Rectangle damage = null;
        // 48 pixels covers the largest rotated sprite, its shadow and AA margins.
        for (Sprite s : next) {
            Rectangle bounds = new Rectangle((int)Math.floor(s.x()) - 48,
                    (int)Math.floor(s.y()) - 48, 98, 98);
            damage = damage == null ? bounds : damage.union(bounds);
        }
        Rectangle dirty = previousDamage == null ? damage
                : damage == null ? previousDamage : previousDamage.union(damage);
        frame = List.copyOf(next); previousDamage = damage;
        if (dirty != null) {
            Rectangle clipped = dirty.intersection(new Rectangle(0, 0, getWidth(), getHeight()));
            if (!clipped.isEmpty()) repaint(clipped.x, clipped.y, clipped.width, clipped.height);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        if (started == 0 || ended) return;
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            TableEnvelope.quality(g);
            for (Sprite s : frame) TableEnvelope.cardBack(g, s.x(), s.y(), s.scale(), s.angle());
            String label = "DEALING THE EVIDENCE";
            g.setFont(LABEL_FONT);
            int w = g.getFontMetrics().stringWidth(label) + 24;
            g.setColor(LABEL_BG); g.fillRoundRect((getWidth() - w) / 2, 8, w, 28, 10, 10);
            g.setColor(TableEnvelope.GOLD); TableEnvelope.centered(g, label, getWidth() / 2.0, 27);
        } finally { g.dispose(); }
    }
}
