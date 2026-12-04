package activation.Screen;

import Networking.NetworkAddressResolver;
import Networking.NetworkAddressResolver.NetworkAddress;
import Networking.NetworkAddressResolver.NetworkType;
import ui.noir.NoirActionButton;
import ui.noir.NoirComboBox;
import ui.noir.NoirTheme;

import javax.swing.*;
import java.awt.*;
import java.net.SocketException;
import java.util.List;

/** Select an OS network interface; this does not pair devices or create a PAN. */
final class NetworkInterfacePicker extends JPanel {
    enum Mode {
        AUTO("Automatic routing (existing Wi-Fi / LAN)"),
        LAN("Local network / Wi-Fi hotspot"),
        PAN("Bluetooth PAN"),
        MANUAL("Specific interface (including unlabelled PAN)");
        private final String label;
        Mode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final NoirComboBox<Mode> mode;
    private final NoirComboBox<NetworkAddress> addresses = new NoirComboBox<>();
    private final JLabel status = new JLabel();
    private List<NetworkAddress> available = List.of();
    private String detectionError;
    private Runnable onChange = () -> {};
    private boolean updating;

    NetworkInterfacePicker(boolean hosting) {
        super(new BorderLayout(0, 6));
        setOpaque(false);
        mode = new NoirComboBox<>(hosting ? new Mode[]{Mode.LAN, Mode.PAN, Mode.MANUAL}
                : new Mode[]{Mode.AUTO, Mode.PAN, Mode.MANUAL});
        JLabel title = new JLabel("NETWORK / TRANSPORT");
        title.setFont(NoirTheme.SUBTITLE_FONT);
        title.setForeground(NoirTheme.GOLD);
        JPanel top = new JPanel(new BorderLayout(0, 5));
        top.setOpaque(false);
        top.add(title, BorderLayout.NORTH);
        top.add(mode, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        JPanel adapterRow = new JPanel(new BorderLayout(8, 0));
        adapterRow.setOpaque(false);
        adapterRow.add(addresses, BorderLayout.CENTER);
        NoirActionButton refresh = new NoirActionButton("Refresh", "Adapters",
                NoirActionButton.Style.SECONDARY);
        refresh.setPreferredSize(new Dimension(115, 44));
        refresh.setMinimumSize(new Dimension(100, 44));
        adapterRow.add(refresh, BorderLayout.EAST);
        add(adapterRow, BorderLayout.CENTER);
        status.setFont(NoirTheme.BODY_FONT);
        status.setForeground(NoirTheme.SECONDARY_TEXT);
        status.setPreferredSize(new Dimension(500, 48));
        add(status, BorderLayout.SOUTH);
        setAlignmentX(Component.LEFT_ALIGNMENT);

        mode.addActionListener(e -> populate());
        addresses.addActionListener(e -> { if (!updating) onChange.run(); });
        refresh.addActionListener(e -> refresh());
        refresh();
    }

    void refresh() {
        try {
            available = NetworkAddressResolver.resolveAll();
            detectionError = null;
        } catch (SocketException e) {
            available = List.of();
            detectionError = e.getMessage();
            if (detectionError == null) detectionError = "unknown error";
        }
        populate();
    }

    private void populate() {
        NetworkAddress previous = selected();
        Mode selectedMode = (Mode) mode.getSelectedItem();
        List<NetworkAddress> options = selectedMode == Mode.PAN
                ? available.stream().filter(a -> a.type() == NetworkType.BLUETOOTH_PAN).toList()
                : available;
        updating = true;
        try {
            addresses.setModel(new DefaultComboBoxModel<>(options.toArray(NetworkAddress[]::new)));
            addresses.setEnabled(selectedMode != Mode.AUTO && !options.isEmpty());
            if (selectedMode == Mode.AUTO) {
                addresses.setSelectedIndex(-1);
            } else if (previous != null && options.contains(previous)) {
                addresses.setSelectedItem(previous);
            } else if (selectedMode == Mode.LAN) {
                options.stream().filter(a -> a.type() != NetworkType.VIRTUAL
                        && !a.ipAddress().startsWith("169.254."))
                        .findFirst().ifPresent(addresses::setSelectedItem);
            }
        } finally { updating = false; }
        if (selectedMode == Mode.AUTO) {
            status.setText("<html>Use the system's normal IP routing.</html>");
        } else if (detectionError != null) {
            status.setText("<html>Could not detect adapters. Refresh or check OS settings.</html>");
        } else if (selectedMode == Mode.PAN) {
            status.setText(options.isEmpty()
                    ? "<html>No active Bluetooth PAN IPv4 adapter detected.<br>Join a PAN in OS settings; refresh. If unlabelled, use Specific interface.</html>"
                    : "<html>Both devices must already share an OS-configured Bluetooth PAN.<br>Bluetooth pairing alone is not enough.</html>");
        } else if (options.isEmpty()) {
            status.setText("<html>No usable IPv4 adapters. Configure a network and refresh.</html>");
        } else if (selectedMode == Mode.MANUAL) {
            status.setText("<html>Select the IP of the actual network adapter.<br>Use this if your OS does not label its Bluetooth PAN.</html>");
        } else {
            status.setText("<html>Use an existing LAN or an OS-configured Wi-Fi hotspot.<br>For Bluetooth, select Bluetooth PAN.</html>");
        }
        setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height));
        revalidate();
        onChange.run();
    }

    NetworkAddress selected() { return (NetworkAddress) addresses.getSelectedItem(); }
    boolean automatic() { return mode.getSelectedItem() == Mode.AUTO; }
    boolean requiresSpecificBinding() {
        return mode.getSelectedItem() == Mode.PAN || mode.getSelectedItem() == Mode.MANUAL
                || (selected() != null && selected().type() == NetworkType.BLUETOOTH_PAN);
    }
    void onChange(Runnable callback) { this.onChange = callback; }

    /** Validate that the selected address is still present before using it. */
    NetworkAddress requireAddress() throws SocketException {
        NetworkAddress current = selected();
        if (current == null) throw new IllegalArgumentException("Select an active network adapter or refresh.");
        if (NetworkAddressResolver.resolveAll().stream().noneMatch(a ->
                a.interfaceName().equals(current.interfaceName()) && a.ipAddress().equals(current.ipAddress()))) {
            throw new IllegalArgumentException("The selected network changed. Refresh and select it again.");
        }
        return current;
    }
}
