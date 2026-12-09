package EasterEgg.Effects;

import EasterEgg.EasterEggManager;
import EasterEgg.Triggers.KeySequenceTrigger;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Optional, local-only diversions. No game state or profile data is changed. */
public final class MenuEasterEggs {
    private static final Color BG = new Color(22, 23, 27);
    private static final Color PANEL = new Color(44, 32, 38);
    private static final Color GOLD = new Color(211, 176, 115);
    private static final Color TEXT = new Color(235, 226, 209);
    private static final Font TITLE = new Font("Georgia", Font.BOLD, 24);
    private static final Font BODY = new Font("SansSerif", Font.PLAIN, 15);

    private MenuEasterEggs() {}

    /** Call once during the existing menu Easter egg initialization. */
    public static void register(Window owner, EasterEggManager manager) {
        registerCode(manager, "404", () -> show404(owner));

        registerCode(manager, "MATCH", () -> showMemory(owner));
        registerCode(manager, "42", () -> show42(owner));
    }

    private static void registerCode(EasterEggManager manager, String code, Runnable action) {
        int[] keys = code.chars().map(KeyEvent::getExtendedKeyCodeForChar).toArray();
        manager.register(new KeySequenceTrigger(keys, 2000,
                () -> SwingUtilities.invokeLater(action)));
    }

    private static JDialog dialog(Window owner, String title) {
        JDialog d = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        return d;
    }

    private static JPanel body(String title) {
        JPanel p = new JPanel(new BorderLayout(12, 16));
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(24, 28, 24, 28));
        JLabel heading = new JLabel(title, SwingConstants.CENTER);
        heading.setFont(TITLE);
        heading.setForeground(GOLD);
        p.add(heading, BorderLayout.NORTH);
        return p;
    }

    private static JLabel label(String message) {
        JLabel l = new JLabel(message, SwingConstants.CENTER);
        l.setForeground(TEXT);
        l.setFont(BODY);
        return l;
    }

    private static JButton button(String name, Runnable action) {
        JButton b = new JButton(name);
        b.setFont(BODY.deriveFont(Font.BOLD));
        b.setForeground(GOLD);
        b.setBackground(PANEL);
        b.setOpaque(true);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD), new EmptyBorder(10, 14, 10, 14)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }

    private static void open(JDialog d, JPanel p) {
        d.setContentPane(p);
        d.pack();
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
    }

    private static void show404(Window owner) {
        if (!owner.isShowing()) return;
        JDialog d = dialog(owner, "DeustoMurder - Easter egg");
        JPanel p = body("404 | CULPRIT NOT FOUND");
        JTextArea t = new JTextArea("[ OK ] Detective located\n[ OK ] Evidence located\n[FAIL] Culprit not found\n\nThe culprit has escaped the source code.\n\nThis is an Easter egg. Your game is safe.");
        t.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
        t.setForeground(new Color(154, 204, 160));
        t.setBackground(BG);
        t.setEditable(false);
        t.setFocusable(false);
        t.setBorder(new EmptyBorder(10, 8, 10, 8));
        p.add(t, BorderLayout.CENTER);
        p.add(button("RESTORE REALITY", d::dispose), BorderLayout.SOUTH);
        open(d, p);
    }

    private static void show42(Window owner) {
        if (!owner.isShowing()) return;
        JDialog d = dialog(owner, "The answer");
        JPanel p = body("THE ULTIMATE ANSWER");
        JPanel center = new JPanel(new GridLayout(3, 1, 0, 10));
        center.setOpaque(false);
        JLabel number = label("42");
        number.setFont(new Font("Georgia", Font.BOLD, 72));
        number.setForeground(GOLD);
        center.add(number);
        center.add(label("The answer to life, the universe and everything."));
        center.add(label("Unfortunately, it is not the answer to this murder."));
        p.add(center, BorderLayout.CENTER);
        p.add(button("BACK TO THE INVESTIGATION", d::dispose), BorderLayout.SOUTH);
        open(d, p);
    }

    private static void showCoffee(Window owner) {
        if (!owner.isShowing()) return;
        JDialog d = dialog(owner, "Detective coffee break");
        JPanel p = body("CAFFEINE PROTOCOL");
        JPanel center = new JPanel(new GridLayout(3, 1, 0, 12));
        center.setOpaque(false);
        JLabel status = label("Detective energy: 0%");
        JProgressBar meter = new JProgressBar(0, 5);
        meter.setForeground(GOLD);
        meter.setBackground(PANEL);
        meter.setStringPainted(true);
        meter.setString("0 / 5 cups");
        int[] cups = {0};
        JButton pour = button("POUR COFFEE", () -> {});
        pour.addActionListener(e -> {
            if (cups[0] >= 5) { d.dispose(); return; }
            int n = ++cups[0];
            meter.setValue(n);
            meter.setString(n + " / 5 cups");
            status.setText(n == 5 ? "Maximum caffeine. Suspect the compiler." : "Detective energy: " + n * 20 + "%");
            if (n == 5) pour.setText("RETURN TO WORK");
        });
        center.add(status);
        center.add(meter);
        center.add(pour);
        p.add(center, BorderLayout.CENTER);
        p.add(button("CLOSE", d::dispose), BorderLayout.SOUTH);
        open(d, p);
    }

    private static void showMemory(Window owner) {
        if (!owner.isShowing()) return;
        JDialog d = dialog(owner, "Hidden memory game");
        JPanel p = body("EVIDENCE MEMORY");
        MemoryPanel memory = new MemoryPanel();
        p.add(memory, BorderLayout.CENTER);
        JPanel controls = new JPanel(new GridLayout(1, 2, 8, 0));
        controls.setOpaque(false);
        controls.add(button("NEW GAME", memory::reset));
        controls.add(button("CLOSE", d::dispose));
        p.add(controls, BorderLayout.SOUTH);
        try { open(d, p); } finally { memory.stop(); }
    }

    static final class MemoryPanel extends JPanel {
        private static final String[] SYMBOLS = {"KEY", "ROPE", "INK", "NOTE", "MAP", "CLOCK", "BOOK", "LENS"};
        private final JButton[] cards = new JButton[16];
        private final List<String> deck = new ArrayList<>();
        private final boolean[] matched = new boolean[16];
        private final JLabel status = label("");
        private int first = -1, second = -1, moves, pairs;
        private final Timer hide = new Timer(700, e -> hideMismatch());

        MemoryPanel() {
            super(new BorderLayout(8, 12));
            setOpaque(false);
            hide.setRepeats(false);
            JPanel grid = new JPanel(new GridLayout(4, 4, 7, 7));
            grid.setOpaque(false);
            for (int i = 0; i < cards.length; i++) {
                final int index = i;
                cards[i] = button("DM", () -> flip(index));
                cards[i].setPreferredSize(new Dimension(95, 78));
                grid.add(cards[i]);
            }
            add(status, BorderLayout.NORTH);
            add(grid, BorderLayout.CENTER);
            reset();
        }

        void reset() {
            stop();
            deck.clear();
            for (String s : SYMBOLS) { deck.add(s); deck.add(s); }
            Collections.shuffle(deck);
            java.util.Arrays.fill(matched, false);
            first = second = -1;
            moves = pairs = 0;
            for (JButton card : cards) {
                card.setText("DM");
                card.setEnabled(true);
            }
            updateStatus();
        }

        void flip(int index) {
            if (matched[index] || first == index || second != -1) return;
            cards[index].setText(deck.get(index));
            if (first == -1) { first = index; return; }
            second = index;
            moves++;
            if (deck.get(first).equals(deck.get(second))) {
                matched[first] = matched[second] = true;
                cards[first].setEnabled(false);
                cards[second].setEnabled(false);
                pairs++;
                first = second = -1;
            } else {
                hide.restart();
            }
            updateStatus();
        }

        private void hideMismatch() {
            if (first >= 0 && second >= 0) {
                cards[first].setText("DM");
                cards[second].setText("DM");
            }
            first = second = -1;
        }

        private void updateStatus() {
            status.setText((pairs == 8 ? "All evidence recovered!  " : "")
                    + pairs + " / 8 pairs  |  " + moves + " attempts");
        }

        void stop() { hide.stop(); }
    }
}
