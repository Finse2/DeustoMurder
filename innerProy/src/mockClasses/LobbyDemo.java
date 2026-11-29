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
    private static final List<String> NAMES = List.of("Iñaki", "Leonor", "Mateo", "Elena");
    private static final int[] REFERENCE_CAST = {0, 4, 1, 5};
    private static final Color INK = new Color(22, 25, 26);
    private static final Color BUTTON = new Color(33, 36, 37);
    private static final Color GOLD = new Color(208, 176, 120);
    private static final Color CREAM = new Color(244, 233, 209);

    public static LobbyRoster.Entry entry(int slot, int sessionId) {
        return entry(slot, sessionId, REFERENCE_CAST[slot]);
    }

    private static LobbyRoster.Entry entry(int slot, int sessionId, int character) {
        return new LobbyRoster.Entry(sessionId, NAMES.get(slot), "Demo", new UUID(0, slot + 1L),
                slot, character, slot == 0, false, null);
    }

    public static List<LobbyRoster.Entry> fullRoster() {
        List<LobbyRoster.Entry> roster = new ArrayList<>();
        for (int slot = 0; slot < NAMES.size(); slot++) roster.add(entry(slot, slot + 1));
        return List.copyOf(roster);
    }

    private final LobbyScene scene = new LobbyScene();
    private final List<LobbyRoster.Entry> roster = new ArrayList<>();
    private final JComboBox<String> player = new JComboBox<>(NAMES.toArray(String[]::new));
    private final JLabel count = new JLabel();
    private int nextSessionId = 100;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LobbyDemo().open());
    }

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

    private void add(int slot) {
        if (roster.stream().anyMatch(member -> member.slot() == slot)) return;
        List<Integer> available = new ArrayList<>();
        for (int role = 0; role < LobbyStatePacket.CHARACTER_COUNT; role++) available.add(role);
        for (LobbyRoster.Entry member : roster) available.remove(Integer.valueOf(member.character()));
        int character = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        roster.add(entry(slot, nextSessionId++, character));
    }

    private void publish() {
        roster.sort(Comparator.comparingInt(LobbyRoster.Entry::slot));
        scene.setRoster(List.copyOf(roster), null);
        count.setText(roster.size() + " / " + LobbyStatePacket.CAPACITY);
    }
}
