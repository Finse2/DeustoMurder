package mockClasses;

import Networking.packets.LobbyStatePacket;
import activation.Screen.Lobby.LobbyRoster;
import activation.Screen.Lobby.LobbyScene;
import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.UUID;

/** Offline roster simulator. Uses the same scene and roster snapshots as the real lobby. */
public final class LobbyDemo {
    /** Names stored as <code>List&lt;String&gt;</code>. */
    private static final List<String> NAMES = List.of("Iñaki", "Leonor", "Mateo", "Elena");
    /** Reference cast stored as <code>int[]</code>. */
    private static final int[] REFERENCE_CAST = {0, 4, 1, 5};
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = new Color(22, 25, 26);
    /** Button stored as <code>Color</code>. */
    private static final Color BUTTON = new Color(33, 36, 37);
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(208, 176, 120);
    /** Cream stored as <code>Color</code>. */
    private static final Color CREAM = new Color(244, 233, 209);

    /**
     * Returns the result of the entry operation.
     * Delegates to <code>entry</code>.
     *
     * @param slot slot (<code>int</code>)
     * @param sessionId session ID (<code>int</code>)
     * @return the resulting <code>LobbyRoster.Entry</code> value
     */
    public static LobbyRoster.Entry entry(int slot, int sessionId) {
        return entry(slot, sessionId, REFERENCE_CAST[slot]);
    }

    /**
     * Returns the result of the entry operation.
     *
     * @param slot slot (<code>int</code>)
     * @param sessionId session ID (<code>int</code>)
     * @param character character (<code>int</code>)
     * @return the resulting <code>LobbyRoster.Entry</code> value
     */
    private static LobbyRoster.Entry entry(int slot, int sessionId, int character) {
        return new LobbyRoster.Entry(sessionId, NAMES.get(slot), "Demo", new UUID(0, slot + 1L),
                slot, character, slot == 0, false, null);
    }

    /**
     * Returns the result of the full roster operation.
     *
     * @return the resulting <code>List&lt;LobbyRoster.Entry&gt;</code> value
     */
    public static List<LobbyRoster.Entry> fullRoster() {
        List<LobbyRoster.Entry> roster = new ArrayList<>();
        for (int slot = 0; slot < NAMES.size(); slot++) roster.add(entry(slot, slot + 1));
        return List.copyOf(roster);
    }

    /** Scene stored as <code>LobbyScene</code>. */
    private final LobbyScene scene = new LobbyScene();
    /** Roster stored as <code>List&lt;LobbyRoster.Entry&gt;</code>. */
    private final List<LobbyRoster.Entry> roster = new ArrayList<>();
    /** Player stored as <code>JComboBox&lt;String&gt;</code>. */
    private final JComboBox<String> player = new JComboBox<>(NAMES.toArray(String[]::new));
    /** Count stored as <code>JLabel</code>. */
    private final JLabel count = new JLabel();
    /** Next session ID stored as <code>int</code>. */
    private int nextSessionId = 100;

    /**
     * Entry point for <code>LobbyDemo</code>.
     * Delegates to <code>SwingUtilities.invokeLater</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LobbyDemo().open());
    }

    /**
     * Opens the value or state handled by this method.
     */
    private void open() {
        JFrame frame = new JFrame("Deusto Murder · Courtyard rehearsal");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setMinimumSize(new Dimension(700, 500));
        scene.setPreferredSize(new Dimension(960, 720));
        frame.add(scene, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 7, 10));
        controls.setBackground(INK);
        controls.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(107, 88, 60)));
        player.setBackground(BUTTON);
        player.setForeground(CREAM);
        player.getAccessibleContext().setAccessibleName("Simulated player");
        controls.add(player);
        JButton join = new JButton("Join");
        JButton leave = new JButton("Leave");
        JButton fill = new JButton("Join all");
        JButton clear = new JButton("Leave all");
        JToggleButton pause = new JToggleButton("Pause");
        JCheckBox effects = new JCheckBox("Floor effects", !Boolean.getBoolean("deusto.lobby.lowQuality"));
        for (AbstractButton control : List.of(join, leave, fill, clear, pause)) {
            control.setFont(new Font("SansSerif", Font.BOLD, 12));
            control.setForeground(control == join ? INK : CREAM);
            control.setBackground(control == join ? GOLD : BUTTON);
            control.setOpaque(true);
            control.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(
                    control == join ? GOLD : new Color(86, 82, 73)), BorderFactory.createEmptyBorder(7, 10, 7, 10)));
            controls.add(control);
        }
        effects.setForeground(CREAM);
        effects.setOpaque(false);
        count.setFont(new Font("Georgia", Font.BOLD, 14));
        count.setForeground(GOLD);
        controls.add(effects);
        controls.add(count);
        frame.add(controls, BorderLayout.SOUTH);
        publish();

        // Populate one at a time on launch. Any membership edit takes over the rehearsal.
        Timer arrivals = new Timer(1250, null);
        arrivals.addActionListener(e -> {
            int slot = roster.size();
            if (slot < NAMES.size()) add(slot);
            if (roster.size() == NAMES.size()) arrivals.stop();
            publish();
        });
        join.addActionListener(e -> { arrivals.stop(); add(player.getSelectedIndex()); publish(); });
        leave.addActionListener(e -> {
            arrivals.stop();
            roster.removeIf(member -> member.slot() == player.getSelectedIndex());
            publish();
        });
        fill.addActionListener(e -> {
            arrivals.stop();
            for (int slot = 0; slot < NAMES.size(); slot++) add(slot);
            publish();
        });
        clear.addActionListener(e -> { arrivals.stop(); roster.clear(); publish(); });
        pause.addActionListener(e -> {
            scene.setPaused(pause.isSelected());
            pause.setText(pause.isSelected() ? "Resume" : "Pause");
        });
        effects.addActionListener(e -> scene.setEffects(effects.isSelected(), effects.isSelected()));
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                arrivals.stop();
                scene.close();
            }
        });
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        arrivals.start();
    }

    /**
     * Adds the value or state handled by this method.
     *
     * @param slot slot (<code>int</code>)
     */
    private void add(int slot) {
        if (roster.stream().anyMatch(member -> member.slot() == slot)) return;
        List<Integer> available = new ArrayList<>();
        for (int role = 0; role < LobbyStatePacket.CHARACTER_COUNT; role++) available.add(role);
        for (LobbyRoster.Entry member : roster) available.remove(Integer.valueOf(member.character()));
        int character = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        roster.add(entry(slot, nextSessionId++, character));
    }

    /**
     * Performs the publish operation.
     */
    private void publish() {
        roster.sort(Comparator.comparingInt(LobbyRoster.Entry::slot));
        scene.setRoster(List.copyOf(roster), null);
        count.setText(roster.size() + " / " + LobbyStatePacket.CAPACITY);
    }
}
