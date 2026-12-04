package ui.chat;

import Networking.common.ChatChannel;

import ui.noir.NoirScrollBarUI;
import ui.noir.NoirTheme;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Objects;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.Timer;
import ui.noir.NoirEmojiPicker;
import ui.noir.NoirEmojiManager;
import ui.noir.NoirComboBox;
import ui.noir.NoirMessageDialog;
import ui.noir.NoirAvatarRenderer;
import java.time.Duration;
import java.util.function.Predicate;

/** Vista Swing de un Chat. No guarda mensajes ni gestiona sockets. */
public final class ChatRenderer extends JPanel {

    private Predicate<String> localCommandHandler = message -> false;
    private static final Color BACKGROUND = NoirTheme.CHAT_BACKGROUND;
    private static final Color GOLD = NoirTheme.GOLD;
    private static final Color TEXT = NoirTheme.TEXT;
    private static final Color SECONDARY_TEXT = NoirTheme.SECONDARY_TEXT;
    private static final Color BUTTON_BACKGROUND = NoirTheme.SURFACE;
    private static final Color HOVER_BACKGROUND = NoirTheme.HOVER;
    private static final Color BORDER_COLOR = NoirTheme.BORDER;
    private static final Color ONLINE_COLOR = NoirTheme.CHAT_ONLINE;

    private static final int GROUPING_SECONDS = 120;
    private final Chat chat;
    private final DefaultListModel<ChatHistory.Message> messageModel = new DefaultListModel<>();
    private final SmoothMessageList<ChatHistory.Message> messageList = new SmoothMessageList<>(messageModel);
    private final JTextField input = createMessageInput();
    private final JLabel participantCount = new JLabel();

    private ChatChannel activeChannel = ChatChannel.GENERAL;
    private final Map<ChatChannel, Integer> unreadMessages = new java.util.EnumMap<>(ChatChannel.class);
    private final Map<String, Integer> privateUnreadMessages = new java.util.HashMap<>();
    private final CardLayout channelLayout = new CardLayout();
    private final JPanel channelsPanel = new JPanel(channelLayout);
    private final Map<ChatChannel, JButton> channelButtons =
            new java.util.EnumMap<>(ChatChannel.class);

    // PRIVATE CHANNEL
    private final DefaultListModel<ChatHistory.Message> privateModel =
            new DefaultListModel<>();

    private final SmoothMessageList<ChatHistory.Message> privateList = new SmoothMessageList<>(privateModel);

    private final NoirComboBox<String> recipientSelector =
            new NoirComboBox<>();

    private final JTextField privateInput = createMessageInput();

    private boolean updatingRecipients;
    private Runnable updatePrivateSendButton = () -> {};

    // SYSTEM CHANNEL
    private final DefaultListModel<ChatHistory.Message> systemModel =
            new DefaultListModel<>();

    private final SmoothMessageList<ChatHistory.Message> systemList = new SmoothMessageList<>(systemModel);

    // MESSAGE NOTIFICATION
    private final JLabel activityLabel = new JLabel(" ");
    private Timer activityTimer;
    private static final int SHINE_DURATION = 550;
    private final Map<ChatHistory.Message, Long> messageShines = new java.util.IdentityHashMap<>();
    private final Timer messageShineTimer = new Timer(16, e -> updateMessageShines());
    private final Map<ChatChannel, Long> badgeAnimations = new java.util.EnumMap<>(ChatChannel.class);
    private final Timer badgeTimer = new Timer(16, e -> updateBadgeAnimations());
    private JPanel channelTabs;
    private double tabPosition = ChatChannel.GENERAL.ordinal();
    private final Map<ChatChannel, Double> tabHover = new java.util.EnumMap<>(ChatChannel.class);
    private final Timer tabTimer = new Timer(16, e -> updateTabAnimation());
    private static final long IDLE_PERIOD_MS = 4000;
    private static final double IDLE_MOTION_MS = 1200;
    private long idleStartedAt, idleFrameAt;
    private static final long CHANNEL_ACTIVATION_NS = 1_100_000_000L;
    private static final long SYSTEM_ACTIVATION_NS = 1_900_000_000L;
    private static final String SYSTEM_ACCESS_TEXT = "ACCESS ALLOWED";
    private long channelActivationStartedAt;
    private ChatChannel animatingChannel;

    private double activationProgress(ChatChannel channel) {
        if (animatingChannel != channel || channelActivationStartedAt == 0) return 1;
        return Math.max(0, Math.min(1,
                (System.nanoTime() - channelActivationStartedAt) / (double)
                        (channel == ChatChannel.SYSTEM ? SYSTEM_ACTIVATION_NS : CHANNEL_ACTIVATION_NS)));
    }

    private static double ease(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    private double idleProgress(ChatChannel channel, long extraDelay) {
        JButton button = channelButtons.get(channel);
        if (channel == activeChannel || idleStartedAt == 0 || button == null || !button.isShowing()
                || !button.isEnabled() || button.getModel().isPressed()) return 0;
        long elapsed = (idleFrameAt - idleStartedAt) / 1_000_000L;
        long offset = channel.ordinal() * 650L + extraDelay;
        if (elapsed < offset) return 0;
        return Math.min(1, ((elapsed - offset) % IDLE_PERIOD_MS) / IDLE_MOTION_MS);
    }

    private void startMessageShine(ChatHistory.Message message, JList<ChatHistory.Message> list) {
        if (!list.isShowing()) return;
        messageShines.put(message, System.nanoTime());
        list.putClientProperty("messageShines", messageShines);
        messageShineTimer.start();
        list.repaint();
    }

    private void updateMessageShines() {
        long now = System.nanoTime();
        messageShines.entrySet().removeIf(entry -> now - entry.getValue() >= SHINE_DURATION * 1_000_000L);
        if (!isShowing()) messageShines.clear();
        if (messageShines.isEmpty()) messageShineTimer.stop();
        messageList.repaint();
        privateList.repaint();
    }

    private void clearMessageShines() {
        messageShineTimer.stop();
        messageShines.clear();
        messageList.repaint();
        privateList.repaint();
    }

    private void animateBadge(ChatChannel channel) {
        if (!isShowing()) return;
        badgeAnimations.put(channel, System.nanoTime());
        badgeTimer.start();
    }

    private void updateBadgeAnimations() {
        long now = System.nanoTime();
        badgeAnimations.entrySet().removeIf(entry -> now - entry.getValue() >= 320_000_000L);
        if (!isShowing()) badgeAnimations.clear();
        for (JButton button : channelButtons.values()) button.repaint();
        if (badgeAnimations.isEmpty()) badgeTimer.stop();
    }

    private double getBadgeScale(ChatChannel channel) {
        Long start = badgeAnimations.get(channel);
        if (start == null) return 1;
        double t = Math.min(1, (System.nanoTime() - start) / 320_000_000.0);
        return 1 + .26 * Math.sin(Math.PI * t) * (1 - .5 * t);
    }

    private static Color blendTabColor(Color a, Color b, double p) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
    }

    private void updateTabAnimation() {
        double target = activeChannel.ordinal();
        boolean showing = isShowing();
        tabPosition += (target - tabPosition) * .22;
        if (!showing || Math.abs(target - tabPosition) < .005) tabPosition = target;
        boolean running = showing && tabPosition != target;
        for (var entry : channelButtons.entrySet()) {
            JButton button = entry.getValue();
            double goal = showing && button.isEnabled() && button.getModel().isRollover() ? 1 : 0;
            double p = tabHover.getOrDefault(entry.getKey(), 0.0);
            double next = p + (goal - p) * .24;
            if (!showing || Math.abs(goal - next) < .008) next = goal;
            tabHover.put(entry.getKey(), next);
            running |= showing && next != goal;
        }
        if (showing && channelTabs != null && channelTabs.isShowing()) {
            idleFrameAt = System.nanoTime();
            if (idleStartedAt == 0) idleStartedAt = idleFrameAt;
            if (animatingChannel != null && activationProgress(animatingChannel) >= 1) {
                animatingChannel = null;
                channelActivationStartedAt = 0;
            }
            tabTimer.setDelay(running || animatingChannel != null ? 16 : 33);
        } else {
            tabTimer.stop();
            idleStartedAt = idleFrameAt = 0;
            animatingChannel = null;
            channelActivationStartedAt = 0;
        }
        if (channelTabs != null) channelTabs.repaint();
    }

    @Override public void removeNotify() {
        clearMessageShines();
        badgeTimer.stop();
        badgeAnimations.clear();
        tabTimer.stop();
        idleStartedAt = idleFrameAt = 0;
        animatingChannel = null;
        channelActivationStartedAt = 0;
        tabHover.clear();
        tabPosition = activeChannel.ordinal();
        if (activityTimer != null) activityTimer.stop();
        super.removeNotify();
    }

    public ChatRenderer(Chat chat) {
        this(chat, Map.of());
    }

    public ChatRenderer(Chat chat, Map<String, Color> playerColors) {
        super(new BorderLayout(0, 2));
        this.chat = Objects.requireNonNull(chat, "chat");
        Objects.requireNonNull(playerColors, "playerColors");
        setBackground(BACKGROUND);

        // COMMUNICATIONS HEADER
        add(createChatHeader(), BorderLayout.NORTH);

        messageList.setBackground(BACKGROUND);

        messageList.setSelectionBackground(BACKGROUND);
        messageList.setSelectionForeground(TEXT);

        messageList.setFocusable(false);

        messageList.setFixedCellHeight(-1);
        messageList.setFixedCellWidth(-1);

        messageList.setCellRenderer(
                new BubbleRenderer(
                        chat.getLocalPlayer(), playerColors
                )
        );

        messageList.addComponentListener(
                new java.awt.event.ComponentAdapter() {

                    @Override
                    public void componentResized(
                            java.awt.event.ComponentEvent e
                    ) {

                        int width = messageList.getWidth();

                        if (width > 0
                                && messageList.getFixedCellWidth() != width) {

                            messageList.setFixedCellWidth(width);
                            messageList.revalidate();
                            messageList.repaint();
                        }
                    }
                });

        for (ChatHistory.Message message : chat.getHistory().getMessages(ChatChannel.GENERAL)) {
            messageModel.addElement(message);
        }

        JScrollPane scroll = new JScrollPane(messageList,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        scroll.setBackground(BACKGROUND);
        messageList.setBorder(
                BorderFactory.createEmptyBorder(3, 0, 3, 0)
        );
        scroll.setOpaque(true);
        scroll.getViewport().setBackground(BACKGROUND);
        styleScrollBar(scroll.getVerticalScrollBar());
        messageList.attachScrollPane(scroll);

        // MESSAGE INPUT
        input.setToolTipText("Write a message");

        // SEND BUTTON
        AnimatedSendButton sendButton = createSendButton();

        sendButton.addActionListener(event -> sendMessage(sendButton));
        input.addActionListener(event -> sendMessage(sendButton));

        sendButton.setEnabled(!input.getText().isBlank());

        input.getDocument().addDocumentListener(
                new DocumentListener() {

                    private void updateButton() {

                        sendButton.setEnabled(
                                !input.getText().isBlank()
                        );
                    }

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        updateButton();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        updateButton();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        updateButton();
                    }
                });

        // BOTTOM PANEL
        JPanel bottom = new JPanel(new BorderLayout(7, 0));

        bottom.setOpaque(false);

        bottom.setBorder(new EmptyBorder(5, 6, 6, 6));

        JButton emojiButton = createEmojiButton(input);

        JPanel actionButtons = new JPanel(
                new GridLayout(1, 2, 6, 0)
        );

        actionButtons.setOpaque(false);

        actionButtons.add(emojiButton);
        actionButtons.add(sendButton);

        bottom.add(input, BorderLayout.CENTER);

        bottom.add(
                actionButtons,
                BorderLayout.EAST
        );
        // GENERAL CHANNEL
        JPanel generalPanel = new JPanel(
                new BorderLayout(0, 4)
        );

        generalPanel.setBackground(BACKGROUND);

        generalPanel.add(scroll, BorderLayout.CENTER);
        generalPanel.add(bottom, BorderLayout.SOUTH);

        // CHANNEL CONTAINER
        channelsPanel.setBackground(BACKGROUND);

        channelsPanel.add(
                generalPanel,
                ChatChannel.GENERAL.name()
        );

        channelsPanel.add(
                createPrivateChannelPanel(playerColors),
                ChatChannel.PRIVATE.name()
        );

        channelsPanel.add(
                createSystemChannelPanel(),
                ChatChannel.SYSTEM.name()
        );

        // ADD CHANNELS TO CHAT
        add(channelsPanel, BorderLayout.CENTER);

        // DEFAULT CHANNEL
        switchChannel(ChatChannel.GENERAL);

        chat.getHistory().addListener(this::showMessage);
        if (!messageModel.isEmpty()) {
            messageList.ensureIndexIsVisible(messageModel.size() - 1);
        }
    }

    private void incrementPrivateUnread(String player) {

        if (player == null || player.isBlank()) {
            return;
        }

        privateUnreadMessages.merge(
                player,
                1,
                Integer::sum
        );

        refreshPrivateNotifications();
        animateBadge(ChatChannel.PRIVATE);
    }

    private void clearPrivateUnread(String player) {

        if (player == null) {
            return;
        }

        privateUnreadMessages.remove(player);

        refreshPrivateNotifications();
    }

    private int getPrivateUnreadCount(String player) {

        return privateUnreadMessages.getOrDefault(
                player,
                0
        );
    }

    private void refreshPrivateNotifications() {

        int total = 0;

        for (int count : privateUnreadMessages.values()) {

            total += count;
        }

        unreadMessages.put(
                ChatChannel.PRIVATE,
                total
        );

        JButton button =
                channelButtons.get(ChatChannel.PRIVATE);

        if (button != null) {
            button.repaint();
        }

        recipientSelector.repaint();
    }

    private JPanel createChatHeader() {

        JPanel header = new JPanel();

        header.setLayout(
                new BoxLayout(header, BoxLayout.Y_AXIS)
        );

        header.setOpaque(false);

        header.setBorder(
                new EmptyBorder(8, 8, 6, 8)
        );

        // MAIN TITLE
        JLabel title = new JLabel("COMMUNICATIONS");

        title.setFont(NoirTheme.TITLE_FONT);
        title.setForeground(NoirTheme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        // SUBTITLE
        JLabel subtitle = new JLabel(
                "Secure investigation network"
        );

        subtitle.setFont(new Font("Arial", Font.PLAIN, 10));
        subtitle.setForeground(SECONDARY_TEXT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        // TITLE CONTAINER
        JPanel titleContent = new JPanel();

        titleContent.setLayout(
                new BoxLayout(titleContent, BoxLayout.Y_AXIS)
        );

        titleContent.setOpaque(false);

        titleContent.add(title);
        titleContent.add(Box.createVerticalStrut(3));
        titleContent.add(subtitle);

        // CHAT ICON
        JComponent chatIcon = createChatIcon();

        // TITLE ROW
        JPanel titleRow = new JPanel(new BorderLayout(8, 0));

        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        titleRow.add(chatIcon, BorderLayout.WEST);
        titleRow.add(titleContent, BorderLayout.CENTER);

        // PARTICIPANT COUNTER
        participantCount.setFont(
                new Font("Arial", Font.PLAIN, 11)
        );

        participantCount.setForeground(SECONDARY_TEXT);

        updateParticipantCount();

        JLabel statusDot = new JLabel("\u25CF");

        statusDot.setFont(new Font("Arial", Font.PLAIN, 10));
        statusDot.setForeground(ONLINE_COLOR);

        JPanel statusRow = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 5, 0)
        );

        statusRow.setOpaque(false);
        statusRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        statusRow.add(statusDot);
        statusRow.add(participantCount);

        statusRow.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 18)
        );

        // GOLD SEPARATOR
        JPanel separator = new JPanel();

        separator.setBackground(GOLD);
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);

        separator.setPreferredSize(new Dimension(1, 1));

        separator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        // ADD COMPONENTS
        header.add(titleRow);
        header.add(Box.createVerticalStrut(7));
        header.add(statusRow);
        header.add(Box.createVerticalStrut(7));
        header.add(separator);
        header.add(Box.createVerticalStrut(6));
        // CHANNEL NAVIGATION
        header.add(createChannelTabs());

        header.add(Box.createVerticalStrut(5));

        activityLabel.setFont(
                new Font("Arial", Font.ITALIC, 10)
        );

        activityLabel.setForeground(SECONDARY_TEXT);

        activityLabel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        activityLabel.setPreferredSize(
                new Dimension(150, 12)
        );

        activityLabel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 12)
        );

        activityLabel.setVisible(false);

        header.add(activityLabel);

        return header;
    }

    private JComponent createChatIcon() {

        JComponent icon = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                int x = (getWidth() - 28) / 2;
                int y = (getHeight() - 28) / 2;

                g2.translate(x, y);

                g2.setColor(GOLD);

                g2.setStroke(new BasicStroke(
                        1.7f,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                ));

                // SECOND MESSAGE
                g2.drawRoundRect(8, 10, 18, 12, 5, 5);
                g2.drawLine(20, 22, 24, 26);
                g2.drawLine(24, 26, 24, 21);

                // FIRST MESSAGE BACKGROUND
                g2.setColor(BACKGROUND);
                g2.fillRoundRect(2, 2, 19, 15, 5, 5);

                // FIRST MESSAGE BORDER
                g2.setColor(GOLD);
                g2.drawRoundRect(2, 2, 19, 15, 5, 5);

                // MESSAGE TAIL
                g2.drawLine(6, 17, 6, 21);
                g2.drawLine(6, 21, 11, 17);

                // MESSAGE DOTS
                for (int i = 0; i < 3; i++) {

                    g2.fillOval(
                            7 + i * 4,
                            8,
                            2, 2
                    );
                }

                g2.dispose();
            }
        };

        icon.setPreferredSize(new Dimension(32, 32));

        return icon;
    }

    private JPanel createChannelTabs() {

        JPanel tabs = new JPanel(new GridLayout(1, 3, 4, 0)) {
            @Override protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                if (getComponentCount() == 0) return;
                double pos = Math.max(0, Math.min(getComponentCount() - 1, tabPosition));
                int left = (int) Math.floor(pos);
                int right = Math.min(getComponentCount() - 1, left + 1);
                double fraction = pos - left;
                Rectangle a = getComponent(left).getBounds(), b = getComponent(right).getBounds();
                int x = (int) Math.round(a.x + (b.x - a.x) * fraction);
                int width = (int) Math.round(a.width + (b.width - a.width) * fraction);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GOLD);
                g2.fillRoundRect(x + 5, getHeight() - 4, Math.max(0, width - 10), 2, 2, 2);
                g2.dispose();
            }
        };
        channelTabs = tabs;
        tabs.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (tabs.isShowing()) {
                idleStartedAt = idleFrameAt = System.nanoTime();
                tabTimer.start();
            } else {
                tabTimer.stop();
                idleStartedAt = idleFrameAt = 0;
                animatingChannel = null;
                channelActivationStartedAt = 0;
                tabHover.clear();
                tabPosition = activeChannel.ordinal();
            }
        });

        tabs.setOpaque(false);

        tabs.setAlignmentX(Component.LEFT_ALIGNMENT);

        tabs.setPreferredSize(new Dimension(280, 46));

        tabs.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 46)
        );

        for (ChatChannel channel : ChatChannel.values()) {

            JButton button = createChannelButton(channel);

            channelButtons.put(channel, button);

            tabs.add(button);
        }

        return tabs;
    }

    private JButton createChannelButton(ChatChannel channel) {

        String label = switch (channel) {
            case GENERAL -> "General";
            case PRIVATE -> "Private";
            case SYSTEM -> "System";
        };

        JButton button = new JButton(label) {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setRenderingHint(
                        RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                );

                boolean active = activeChannel == channel;

                double hover = tabHover.getOrDefault(channel, 0.0);
                Color base = active ? NoirTheme.DARK_CRIMSON : BUTTON_BACKGROUND;
                Color highlight = active ? blendTabColor(base, GOLD, .22) : HOVER_BACKGROUND;
                g2.setColor(blendTabColor(base, highlight, hover));

                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 2,
                        getHeight() - 2,
                        8, 8
                );

                if (hover > 0) {
                    g2.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(),
                            (int) Math.round(150 * hover)));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 8, 8);
                }
                Color color = active ? GOLD : blendTabColor(SECONDARY_TEXT, GOLD, hover);

                g2.setColor(color);

                Graphics2D icon = (Graphics2D) g2.create();
                icon.translate(getWidth() / 2.0, 14 - 2 * hover);
                double iconScale = 1 + .08 * hover;
                if (channel == ChatChannel.SYSTEM) {
                    iconScale = Math.min(iconScale, Math.max(.25, (getWidth() - 8) / 50.0));
                }
                icon.scale(iconScale, iconScale);
                drawChannelIcon(icon, channel, -9, -9);
                icon.dispose();

                // LABEL
                g2.setColor(color);

                g2.setFont(NoirTheme.CHAT_CHANNEL_FONT);

                FontMetrics fm = g2.getFontMetrics();

                int textX = (
                        getWidth() - fm.stringWidth(label)
                ) / 2;

                g2.drawString(label, textX, 37);

                // UNREAD MESSAGE NOTIFICATION
                int unread = getUnreadCount(channel);

                if (unread > 0) {

                    String notification = unread > 99
                            ? "99+"
                            : String.valueOf(unread);

                    g2.setFont(new Font("Arial", Font.BOLD, 10));

                    FontMetrics metrics = g2.getFontMetrics();

                    int badgeHeight = 16;

                    int badgeWidth = Math.max(
                            16,
                            metrics.stringWidth(notification) + 8
                    );

                    int badgeX = getWidth() - badgeWidth - 4;
                    int badgeY = 3;
                    double scale = getBadgeScale(channel);
                    g2.translate(badgeX + badgeWidth, badgeY);
                    g2.scale(scale, scale);
                    g2.translate(-badgeX - badgeWidth, -badgeY);

                    // BACKGROUND
                    g2.setColor(GOLD);

                    g2.fillRoundRect(
                            badgeX,
                            badgeY,
                            badgeWidth,
                            badgeHeight,
                            16, 16
                    );

                    // NUMBER
                    g2.setColor(BACKGROUND);

                    int numberX = badgeX
                            + (badgeWidth - metrics.stringWidth(notification)) / 2;

                    int numberY = badgeY
                            + (badgeHeight - metrics.getHeight()) / 2
                            + metrics.getAscent();

                    g2.drawString(notification, numberX, numberY);
                }

                g2.dispose();

            }
        };

        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        button.getModel().addChangeListener(e -> {
            double goal = button.isEnabled() && button.getModel().isRollover() ? 1 : 0;
            if (button.isShowing() && tabHover.getOrDefault(channel, 0.0) != goal) {
                tabTimer.start();
            }
        });
        button.addActionListener(event -> switchChannel(channel));

        return button;
    }

    private JButton createEmojiButton(JTextField target) {

        JButton button = new JButton() {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                // BACKGROUND

                if (getModel().isPressed()) {

                    g2.setColor(NoirTheme.DARK_CRIMSON);

                } else if (getModel().isRollover()) {

                    g2.setColor(NoirTheme.HOVER);

                } else {

                    g2.setColor(NoirTheme.SURFACE);
                }

                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        8, 8
                );

                // BORDER

                g2.setColor(
                        getModel().isRollover() || hasFocus()
                                ? NoirTheme.GOLD
                                : NoirTheme.INNER_BORDER
                );

                g2.drawRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        8, 8
                );

                // SMILE ICON

                g2.setColor(NoirTheme.GOLD);

                g2.setStroke(
                        new BasicStroke(
                                1.7f,
                                BasicStroke.CAP_ROUND,
                                BasicStroke.JOIN_ROUND
                        )
                );

                int x = getWidth() / 2;
                int y = getHeight() / 2;

                g2.drawOval(
                        x - 11, y - 11,
                        22, 22
                );

                // EYES

                g2.fillOval(x - 5, y - 4, 3, 3);
                g2.fillOval(x + 3, y - 4, 3, 3);

                // SMILE

                g2.drawArc(
                        x - 6, y - 1,
                        12, 8,
                        180, 180
                );

                g2.dispose();
            }
        };

        button.setPreferredSize(
                new Dimension(42, 42)
        );

        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);

        button.setToolTipText("Insert emoji");

        button.getAccessibleContext().setAccessibleName(
                "Insert emoji"
        );

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        NoirEmojiPicker picker = new NoirEmojiPicker(target);

        button.addActionListener(event -> {

            if (picker.isVisible()) {

                picker.setVisible(false);

            } else {

                picker.show(
                        button,
                        button.getWidth()
                                - picker.getPreferredSize().width,
                        -picker.getPreferredSize().height - 6
                );
            }
        });

        return button;
    }

    private void drawChannelIcon(
            Graphics2D graphics,
            ChatChannel channel,
            int x,
            int y
    ) {

        Graphics2D g2 = (Graphics2D) graphics.create();

        g2.translate(x, y);

        g2.setStroke(new BasicStroke(
                1.5f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));

        double p = idleProgress(channel, 0);
        switch (channel) {
            case GENERAL -> {
                double t = activationProgress(channel);
                if (t < 1) paintHighFive(g2, t);
                else paintGeneralIdle(g2, p, idleProgress(channel, 180));
            }
            case PRIVATE -> {
                double t = activationProgress(channel);
                if (channel == activeChannel) paintUnlock(g2, t);
                else {
                    g2.rotate(Math.toRadians(9 * Math.sin(2 * Math.PI * p)), 9, 9);
                    paintLock(g2, 0);
                }
            }
            case SYSTEM -> paintSystemTerminal(g2, channel == activeChannel,
                    activationProgress(channel), p);
        }
        g2.dispose();
    }

    private static void paintGeneralIdle(Graphics2D g, double first, double second) {
        Graphics2D person = (Graphics2D) g.create();
        person.translate(0, -1.6 * Math.sin(2 * Math.PI * first));
        person.drawOval(3, 1, 6, 6);
        person.drawRoundRect(1, 9, 10, 7, 4, 4);
        person.dispose();
        person = (Graphics2D) g.create();
        person.translate(0, -1.6 * Math.sin(2 * Math.PI * second));
        person.drawArc(10, 1, 6, 6, -90, 180);
        person.drawArc(10, 9, 7, 7, -90, 180);
        person.dispose();
    }

    private static void paintHighFive(Graphics2D g, double t) {
        double visibility = Math.min(ease(t / .12), ease((1 - t) / .16));
        Graphics2D original = (Graphics2D) g.create();
        original.setComposite(AlphaComposite.SrcOver.derive((float) (1 - visibility)));
        paintGeneralIdle(original, 0, 0);
        original.dispose();

        Graphics2D people = (Graphics2D) g.create();
        people.setComposite(AlphaComposite.SrcOver.derive((float) visibility));
        double reach = ease((t - .12) / .30) * (1 - ease((t - .60) / .24));
        double lift = -1.1 * reach;
        for (int side : new int[]{-1, 1}) {
            double cx = 9 + side * 6;
            people.draw(new java.awt.geom.Ellipse2D.Double(cx - 2.5, 1 + lift, 5, 5));
            people.draw(new java.awt.geom.RoundRectangle2D.Double(cx - 3.2, 9 + lift,
                    6.4, 7, 3, 3));
            double shoulderX = cx - side * 2.6, shoulderY = 10 + lift;
            double handX = shoulderX + (9 - shoulderX) * reach;
            double handY = shoulderY + 3 - 9 * reach;
            java.awt.geom.Path2D arm = new java.awt.geom.Path2D.Double();
            arm.moveTo(shoulderX, shoulderY);
            arm.lineTo(shoulderX - side * reach * 1.8, shoulderY - 2 * reach);
            arm.lineTo(handX, handY);
            people.draw(arm);
            people.fill(new java.awt.geom.Ellipse2D.Double(handX - .8, handY - .8, 1.6, 1.6));
        }
        if (t >= .42 && t < .66) {
            double spark = (t - .42) / .24;
            people.setComposite(AlphaComposite.SrcOver.derive((float) (1 - spark)));
            people.setColor(new Color(255, 226, 167));
            people.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 5; i++) {
                double angle = Math.PI + i * Math.PI / 4;
                double radius = 2.2 + spark * 2.6;
                people.draw(new java.awt.geom.Line2D.Double(
                        9 + Math.cos(angle) * radius, 3 + Math.sin(angle) * radius,
                        9 + Math.cos(angle) * (radius + 1.7), 3 + Math.sin(angle) * (radius + 1.7)));
            }
        }
        people.dispose();
    }

    private static void paintLock(Graphics2D g, double opening) {
        g.drawRoundRect(2, 7, 14, 10, 3, 3);
        Graphics2D arch = (Graphics2D) g.create();
        arch.rotate(Math.toRadians(36 * opening), 13, 7);
        arch.drawArc(5, 0, 8, 12, 0, 180);
        arch.drawLine(13, 6, 13, 7);
        arch.drawLine(5, 6, 5, 7);
        arch.dispose();
        g.fillOval(8, 11, 2, 2);
        g.drawLine(9, 12, 9, 15);
    }

    private static void paintUnlock(Graphics2D g, double t) {
        paintLock(g, ease((t - .48) / .24));
        if (t >= .94) return;
        double arrival = ease(t / .34);
        double leave = ease((t - .73) / .21);
        double tipX = 9 - 18 * (1 - arrival) - 16 * leave;
        double opacity = Math.min(ease(t / .13), 1 - leave);
        Graphics2D key = (Graphics2D) g.create();
        key.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
        key.setColor(new Color(255, 218, 151));
        key.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        key.translate(tipX, 12);
        key.rotate(Math.toRadians(50 * ease((t - .34) / .24) * (1 - leave)));
        key.drawOval(-13, -2, 4, 4);
        key.drawLine(-9, 0, 0, 0);
        key.drawLine(-3, 0, -3, 2);
        key.drawLine(-1, 0, -1, 2);
        key.dispose();
    }

    private static String systemTerminalText(double progress) {
        double typing = Math.max(0, Math.min(1, (progress - .18) / .62));
        int count = (int) Math.floor(typing * SYSTEM_ACCESS_TEXT.length());
        return SYSTEM_ACCESS_TEXT.substring(0, Math.min(count, SYSTEM_ACCESS_TEXT.length()));
    }

    private static void paintSystemTerminal(Graphics2D graphics, boolean active,
                                            double progress, double idle) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Color outline = g.getColor();
            double expansion = active ? ease(progress / .18) : 0;
            double width = 24 + 24 * expansion;
            double left = 9 - width / 2;
            int top = -2, height = 20;
            g.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            java.awt.geom.RoundRectangle2D monitor = new java.awt.geom.RoundRectangle2D.Double(
                    left, top, width, height, 3, 3);
            g.setColor(BACKGROUND);
            g.fill(monitor);
            g.setColor(outline);
            g.draw(monitor);
            g.drawLine(9, 18, 9, 22);
            g.drawLine(3, 22, 15, 22);

            Graphics2D screen = (Graphics2D) g.create();
            try {
                screen.clip(new java.awt.geom.Rectangle2D.Double(left + 2, top + 2, width - 4, height - 4));
                if (!active || progress < .18) {
                    screen.setColor(outline);
                    screen.drawLine(2, 4, 5, 7);
                    screen.drawLine(5, 7, 2, 10);
                    double pulse = Math.sin(Math.PI * idle);
                    screen.setComposite(AlphaComposite.SrcOver.derive((float) (1 - .75 * pulse)));
                    screen.drawLine(8, 11, 14, 11);
                    return;
                }
                String typed = systemTerminalText(progress);
                String first = typed.substring(0, Math.min(6, typed.length()));
                String second = typed.length() > 7 ? typed.substring(7) : "";
                boolean finished = typed.length() == SYSTEM_ACCESS_TEXT.length();
                screen.setFont(new Font(Font.MONOSPACED, Font.BOLD, 8));
                screen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                screen.setColor(finished ? new Color(151, 221, 165) : new Color(246, 213, 155));
                int x = (int) Math.ceil(left + 4);
                screen.drawString(first, x, 6);
                screen.drawString(second, x, 14);
                if (!finished && ((int) (progress * 12)) % 2 == 0) {
                    FontMetrics fm = screen.getFontMetrics();
                    String line = typed.length() < 7 ? first : second;
                    int cursorX = x + fm.stringWidth(line);
                    int cursorY = typed.length() < 7 ? 7 : 15;
                    screen.drawLine(cursorX, cursorY, cursorX + 3, cursorY);
                }
            } finally { screen.dispose(); }
        } finally { g.dispose(); }
    }

    private void switchChannel(ChatChannel channel) {
        messageList.cancelAnimations();
        privateList.cancelAnimations();
        systemList.cancelAnimations();

        clearMessageShines();
        boolean changed = activeChannel != channel;
        activeChannel = channel;
        if (changed) {
            animatingChannel = isShowing() ? channel : null;
            channelActivationStartedAt = animatingChannel == null ? 0 : System.nanoTime();
        }
        if (isShowing()) {
            tabTimer.setDelay(16);
            tabTimer.start();
        }
        else tabPosition = channel.ordinal();
        if (channelTabs != null) channelTabs.repaint();

        if (channel != ChatChannel.PRIVATE) {

            clearUnread(channel);
        }

        channelLayout.show(
                channelsPanel,
                channel.name()
        );

        switch (channel) {

            case GENERAL -> {

                input.requestFocusInWindow();

                if (!messageModel.isEmpty()) {

                    messageList.ensureIndexIsVisible(
                            messageModel.size() - 1
                    );
                }
            }

            case PRIVATE -> {

                refreshRecipients();

                refreshPrivateConversation();

                String selected = (String)
                        recipientSelector.getSelectedItem();

                clearPrivateUnread(selected);

                privateInput.requestFocusInWindow();
            }

            case SYSTEM -> {

                if (!systemModel.isEmpty()) {

                    systemList.ensureIndexIsVisible(
                            systemModel.size() - 1
                    );
                }
            }
        }

        for (JButton button : channelButtons.values()) {
            button.repaint();
        }

        channelsPanel.revalidate();
        channelsPanel.repaint();
    }

    private void incrementUnread(ChatChannel channel) {

        int current = unreadMessages.getOrDefault(channel, 0);

        unreadMessages.put(channel, current + 1);
        animateBadge(channel);

        JButton button = channelButtons.get(channel);

        if (button != null) {
            button.repaint();
        }
    }

    private void clearUnread(ChatChannel channel) {

        unreadMessages.put(channel, 0);

        JButton button = channelButtons.get(channel);

        if (button != null) {
            button.repaint();
        }
    }

    private int getUnreadCount(ChatChannel channel) {
        return unreadMessages.getOrDefault(channel, 0);
    }

    private JTextField createMessageInput() {

        JTextField field = new JTextField() {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                // BACKGROUND
                g2.setColor(BACKGROUND);

                g2.fillRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        14, 14
                );

                // BORDER
                g2.setColor(hasFocus() ? GOLD : BORDER_COLOR);

                g2.setStroke(
                        new BasicStroke(hasFocus() ? 1.5f : 1f)
                );

                g2.drawRoundRect(
                        1, 1,
                        getWidth() - 3,
                        getHeight() - 3,
                        14, 14
                );

                g2.dispose();

                // USER TEXT
                super.paintComponent(g);

                // PLACEHOLDER
                if (getText().isEmpty()) {

                    Graphics2D placeholder =
                            (Graphics2D) g.create();

                    placeholder.setRenderingHint(
                            RenderingHints.KEY_TEXT_ANTIALIASING,
                            RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                    );

                    placeholder.setColor(SECONDARY_TEXT);
                    placeholder.setFont(getFont());

                    FontMetrics fm =
                            placeholder.getFontMetrics();

                    int y = (getHeight() - fm.getHeight()) / 2
                            + fm.getAscent();

                    placeholder.drawString(
                            "Write a message...",
                            getInsets().left,
                            y
                    );

                    placeholder.dispose();
                }
            }
        };

        // TEXT STYLE
        field.setFont(NoirTheme.CHAT_MESSAGE_FONT);
        field.setForeground(TEXT);
        field.setCaretColor(GOLD);

        // TEXT SELECTION
        field.setSelectionColor(HOVER_BACKGROUND);
        field.setSelectedTextColor(TEXT);

        field.setOpaque(false);

        // INTERNAL PADDING
        field.setBorder(
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        );

        field.setPreferredSize(new Dimension(200, 38));

        // FOCUS EFFECT
        field.addFocusListener(new java.awt.event.FocusAdapter() {

            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                field.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                field.repaint();
            }
        });

        return field;
    }

    private AnimatedSendButton createSendButton() {
        return new AnimatedSendButton();
    }

    private static final class AnimatedSendButton extends JButton {
        private static final int SEND_MS = 1000;
        private double progress = 1;
        private long lastFrame;
        private final Timer timer = new Timer(16, e -> tick());

        AnimatedSendButton() {
            setPreferredSize(new Dimension(40, 38));
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Send message");
            getAccessibleContext().setAccessibleName("Send message");
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                        && !isShowing()) finish();
            });
        }

        void playSendAnimation() {
            if (!isShowing()) return;
            progress = 0;
            lastFrame = System.nanoTime();
            timer.restart();
            repaint();
        }

        private void tick() {
            if (!isShowing()) { finish(); return; }
            long now = System.nanoTime();
            double elapsed = Math.min(48, (now - lastFrame) / 1_000_000.0);
            lastFrame = now;
            progress = Math.min(1, progress + elapsed / SEND_MS);
            if (progress >= 1) finish();
            else repaint();
        }

        private void finish() {
            timer.stop();
            progress = 1;
            repaint();
        }

        @Override public void removeNotify() {
            finish();
            super.removeNotify();
        }

        private static Color blend(Color a, Color b, double p) {
            p = Math.max(0, Math.min(1, p));
            return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                    (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                    (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                if (w < 3 || h < 3) return;
                boolean flying = progress < 1;
                Color idle = !isEnabled() ? HOVER_BACKGROUND
                        : getModel().isPressed() ? new Color(174, 139, 76)
                        : getModel().isRollover() ? new Color(235, 204, 145) : GOLD;
                Color bright = new Color(243, 213, 158);
                Color background = flying ? blend(bright, idle,
                        Math.max(0, (progress - .68) / .32)) : idle;
                java.awt.geom.RoundRectangle2D shape = new java.awt.geom.RoundRectangle2D.Double(
                        1, 1, w - 2, h - 2, 12, 12);
                g.setColor(background);
                g.fill(shape);
                g.clip(shape);
                double offset = 0, opacity = 1;
                if (flying && progress < .18) {
                    offset = -3 * Math.sin(Math.PI * progress / .18);
                } else if (flying && progress < .55) {
                    double t = (progress - .18) / .37;
                    offset = 25 * t * t;
                    opacity = 1 - t;
                } else if (flying && progress < .78) {
                    opacity = 0;
                } else if (flying) {
                    double t = (progress - .78) / .22;
                    offset = -10 * (1 - t);
                    opacity = t;
                }
                double scale = Math.min(1, Math.min(w, h) / 25.0);
                if (flying && progress >= .18 && progress < .55) {
                    g.setColor(new Color(65, 38, 22, 100));
                    g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = w / 2, cy = h / 2;
                    for (int i = 0; i < 3; i++) {
                        int x = cx - 8 + (int) offset - i * 4;
                        int y = cy + 8 - (int) offset + i * 4;
                        g.drawLine(x - 5, y + 5, x, y);
                    }
                }
                if (flying && progress >= .55 && progress < .78) {
                    g.setColor(BACKGROUND);
                    g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = w / 2, cy = h / 2;
                    g.drawLine(cx - 6, cy, cx - 2, cy + 4);
                    g.drawLine(cx - 2, cy + 4, cx + 7, cy - 5);
                }
                g.translate(w / 2.0 + offset * scale, h / 2.0 - offset * scale);
                g.scale(scale, scale);
                g.translate(-10, -10);
                g.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
                g.setColor(flying ? blend(BACKGROUND, isEnabled() ? BACKGROUND : SECONDARY_TEXT,
                        Math.max(0, (progress - .78) / .22)) : isEnabled() ? BACKGROUND : SECONDARY_TEXT);
                g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Polygon plane = new Polygon(new int[]{1, 19, 12, 8}, new int[]{8, 1, 19, 12}, 4);
                g.drawPolygon(plane);
                g.drawLine(8, 12, 19, 1);
            } finally { g.dispose(); }
        }
    }

    private void styleScrollBar(JScrollBar scrollBar) {

        scrollBar.setPreferredSize(new Dimension(9, 9));
        scrollBar.setOpaque(false);
        scrollBar.setUnitIncrement(16);
        scrollBar.setUI(new NoirScrollBarUI());
    }

    private void sendMessage(AnimatedSendButton sendButton) {

        String message = input.getText().strip();

        if (message.isBlank()) return;

        try {

            // Intercept local commands before sending.
            if (localCommandHandler.test(message)) {

                input.setText("");
                input.requestFocusInWindow();

                return;
            }

            // Normal chat message.
            chat.send(message);

            sendButton.playSendAnimation();
            input.setText("");

        } catch (RuntimeException exception) {

            NoirMessageDialog.showMessage(
                    this,
                    "MESSAGE NOT SENT",
                    "No se pudo enviar: "
                            + exception.getMessage(),
                    NoirMessageDialog.Type.ERROR
            );
        }
    }

    private void animateMessageReceived(ChatChannel channel) {

        if (activityTimer != null) {
            activityTimer.stop();
        }

        String notification = switch (channel) {

            case GENERAL -> "New message in General";

            case PRIVATE -> "New private message";

            case SYSTEM -> "New system notification";
        };

        activityLabel.setText(notification);

        activityLabel.setVisible(true);
        revalidate();

        activityLabel.setForeground(GOLD);

        final int[] frame = {0};

        activityTimer = new Timer(40, event -> {

            frame[0]++;

            float progress = Math.min(
                    1f,
                    frame[0] / 50f
            );

            int red = (int) (
                    GOLD.getRed()
                            + (SECONDARY_TEXT.getRed()
                            - GOLD.getRed()) * progress
            );

            int green = (int) (
                    GOLD.getGreen()
                            + (SECONDARY_TEXT.getGreen()
                            - GOLD.getGreen()) * progress
            );

            int blue = (int) (
                    GOLD.getBlue()
                            + (SECONDARY_TEXT.getBlue()
                            - GOLD.getBlue()) * progress
            );

            activityLabel.setForeground(
                    new Color(red, green, blue)
            );

            if (progress >= 1f) {

                ((Timer) event.getSource()).stop();

                activityLabel.setText(" ");

                activityLabel.setVisible(false);
                revalidate();
                repaint();
            }
        });

        activityTimer.start();
    }

    private void showMessage(ChatHistory.Message message) {

        Runnable update = () -> {

            switch (message.channel()) {

                case GENERAL -> {

                    messageList.appendMessage(message);
                    if (activeChannel == ChatChannel.GENERAL
                            && !Objects.equals(message.sender(), chat.getLocalPlayer())) {
                        startMessageShine(message, messageList);
                    }

                    if (activeChannel != ChatChannel.GENERAL && !Objects.equals(
                            message.sender(),
                            chat.getLocalPlayer()
                    )) {

                        incrementUnread(ChatChannel.GENERAL);
                    }
                }

                case PRIVATE -> {

                    String previous = (String) recipientSelector.getSelectedItem();
                    refreshRecipients();

                    String localPlayer = chat.getLocalPlayer();

                    boolean mine = Objects.equals(
                            message.sender(),
                            localPlayer
                    );

                    String otherPlayer = mine
                            ? message.recipient()
                            : message.sender();

                    String selected = (String)
                            recipientSelector.getSelectedItem();

                    boolean currentConversation =
                            activeChannel == ChatChannel.PRIVATE
                                    && Objects.equals(
                                    selected, otherPlayer
                            );

                    if (!Objects.equals(previous, selected)) refreshPrivateConversation();
                    else if (Objects.equals(selected, otherPlayer)) appendPrivateMessages();

                    if (currentConversation) {
                        if (!mine) {
                            for (int i = privateModel.size() - 1; i >= 0; i--) {
                                ChatHistory.Message displayed = privateModel.getElementAt(i);
                                if (Objects.equals(displayed, message)) {
                                    startMessageShine(displayed, privateList);
                                    break;
                                }
                            }
                        }
                        clearPrivateUnread(otherPlayer);
                    } else if (!mine) {
                        incrementPrivateUnread(otherPlayer);
                    }
                    if (activeChannel == ChatChannel.PRIVATE && !Objects.equals(previous, selected)) {
                        clearPrivateUnread(selected);
                    }
                }

                case SYSTEM -> {

                    systemList.appendMessage(message);

                    if (activeChannel != ChatChannel.SYSTEM) {

                        incrementUnread(ChatChannel.SYSTEM);
                    }
                }
            }

            updateParticipantCount();

            if (!Objects.equals(
                    message.sender(),
                    chat.getLocalPlayer()
            )) {

                animateMessageReceived(message.channel());
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            update.run();
        } else {
            SwingUtilities.invokeLater(update);
        }
    }

    private void updateParticipantCount() {
        int participants = chat.getParticipants().size();
        participantCount.setText(
                participants + " participants"
        );
    }

    public Chat getChat() {
        return chat;
    }

    public int getDisplayedMessageCount() {
        return messageModel.size();
    }

    /** Las burbujas son parte de la vista, no necesitan otra clase pública. */
    private static final class BubbleRenderer extends JPanel
            implements ListCellRenderer<ChatHistory.Message> {

        private static final DateTimeFormatter TIME =
                DateTimeFormatter.ofPattern("HH:mm");

        private static final Color OTHER_BUBBLE =
                NoirTheme.CHAT_OTHER_BUBBLE;

        private static final Color MY_BUBBLE =
                NoirTheme.CHAT_MY_BUBBLE;

        private final String localPlayer;
        private final Map<String, Color> playerColors;

        private final JLabel senderLabel = new JLabel();
        private final JLabel timeLabel = new JLabel();

        private final JTextPane messageLabel = new JTextPane();

        private final JPanel messageContainer =
                new JPanel(new BorderLayout(0, 4));

        private final JPanel header =
                new JPanel(new BorderLayout(6, 0));

        private boolean mine;
        private boolean grouped = false;
        private double shineProgress = 1.0;

        private String avatarName = "";
        private Color avatarColor = GOLD;

        // ROUNDED MESSAGE BUBBLE

        private final JPanel bubble =
                new JPanel(new BorderLayout()) {

                    @Override
                    protected void paintComponent(Graphics g) {

                        Graphics2D g2 = (Graphics2D) g.create();

                        g2.setRenderingHint(
                                RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON
                        );

                        // Background
                        g2.setColor(mine ? MY_BUBBLE : OTHER_BUBBLE);

                        g2.fillRoundRect(
                                0, 0,
                                getWidth() - 1,
                                getHeight() - 1,
                                16, 16
                        );

                        // Border
                        g2.setColor(mine
                                ? NoirTheme.CHAT_MY_BORDER
                                : NoirTheme.CHAT_OTHER_BORDER);

                        g2.drawRoundRect(
                                0, 0,
                                getWidth() - 1,
                                getHeight() - 1,
                                16, 16
                        );

                        if (shineProgress < 1.0 && getWidth() > 3 && getHeight() > 3) {
                            int w = getWidth(), h = getHeight();
                            float band = Math.max(15f, w * .35f);
                            float x = (float) (-band - h * .5 + (w + band * 2 + h * .5) * shineProgress);
                            g2.setPaint(new LinearGradientPaint(x, 0, x + band, band * .5f,
                                    new float[]{0f, .5f, 1f},
                                    new Color[]{new Color(236, 210, 165, 0), new Color(255, 225, 175, 65),
                                            new Color(236, 210, 165, 0)}));
                            g2.fillRoundRect(1, 1, w - 3, h - 3, 16, 16);
                        }
                        g2.dispose();
                    }
                };

        // PLAYER AVATAR

        private final JComponent avatar = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                super.paintComponent(g);

                int size = Math.min(
                        getWidth(),
                        getHeight()
                ) - 4;

                int x = (getWidth() - size) / 2;

                int y = 2;

                NoirAvatarRenderer.paint(
                        g,
                        avatarName,
                        avatarColor,
                        x,
                        y,
                        size
                );
            }
        };

        // CONSTRUCTOR

        private BubbleRenderer(
                String localPlayer,
                Map<String, Color> playerColors
        ) {

            super(new BorderLayout(7, 0));

            this.localPlayer = localPlayer;
            this.playerColors = Map.copyOf(playerColors);

            setOpaque(true);
            setBackground(BACKGROUND);

            setBorder(
                    BorderFactory.createEmptyBorder(5, 6, 5, 6)
            );

            // AVATAR
            avatar.setPreferredSize(new Dimension(36, 38));

            // HEADER
            senderLabel.setFont(NoirTheme.CHAT_USERNAME_FONT);

            timeLabel.setFont(NoirTheme.CHAT_TIMESTAMP_FONT);

            timeLabel.setForeground(SECONDARY_TEXT);

            header.setOpaque(false);

            header.add(senderLabel, BorderLayout.CENTER);
            header.add(timeLabel, BorderLayout.EAST);

            // MESSAGE TEXT
            messageLabel.setEditable(false);
            messageLabel.setFocusable(false);
            messageLabel.setOpaque(false);

            messageLabel.setForeground(TEXT);

            messageLabel.setFont(NoirTheme.CHAT_MESSAGE_FONT);

            messageLabel.setBorder(null);
            messageLabel.setMargin(new Insets(0, 0, 0, 0));

            // MESSAGE BUBBLE
            bubble.setOpaque(false);

            bubble.setBorder(
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)
            );

            bubble.add(messageLabel, BorderLayout.CENTER);

            // MESSAGE CONTAINER
            messageContainer.setOpaque(false);

            messageContainer.add(header, BorderLayout.NORTH);
            messageContainer.add(bubble, BorderLayout.CENTER);
        }

        private boolean shouldGroupMessage(
                JList<? extends ChatHistory.Message> list,
                ChatHistory.Message current,
                int index
        ) {

            if (index <= 0) {
                return false;
            }

            ChatHistory.Message previous =
                    list.getModel().getElementAt(index - 1);

            // SAME SENDER

            if (!Objects.equals(
                    previous.sender(),
                    current.sender()
            )) {

                return false;
            }

            // SAME CHANNEL

            if (previous.channel() != current.channel()) {

                return false;
            }

            // SAME PRIVATE CONVERSATION

            if (!Objects.equals(
                    previous.recipient(),
                    current.recipient()
            )) {

                return false;
            }

            // TIME BETWEEN MESSAGES

            long seconds = Duration.between(
                    previous.time(),
                    current.time()
            ).getSeconds();

            if (seconds < 0) {
                return false;
            }

            return seconds <= GROUPING_SECONDS;
        }

        // IMPROVE PLAYER COLOR CONTRAST

        private static Color readable(Color color) {

            double brightness =
                    0.2126 * color.getRed()
                            + 0.7152 * color.getGreen()
                            + 0.0722 * color.getBlue();

            if (brightness >= 145) {
                return color;
            }

            return new Color(
                    (color.getRed() + 255) / 2,
                    (color.getGreen() + 255) / 2,
                    (color.getBlue() + 255) / 2
            );
        }

        // RENDER MESSAGE

        @Override
        public Component getListCellRendererComponent(
                JList<? extends ChatHistory.Message> list,
                ChatHistory.Message message,
                int index,
                boolean selected,
                boolean focused
        ) {

            removeAll();
            shineProgress = 1.0;
            if (list.getClientProperty("messageShines") instanceof Map<?, ?> shines
                    && shines.get(message) instanceof Long startedAt) {
                shineProgress = Math.min(1.0, (System.nanoTime() - startedAt) / (SHINE_DURATION * 1_000_000.0));
            }
            mine = message.sender().equals(localPlayer);

            grouped = shouldGroupMessage(
                    list,
                    message,
                    index
            );

            // SHOW HEADER ONLY FOR NEW GROUPS

            header.setVisible(!grouped);

            // SHOW AVATAR ONLY FOR NEW GROUPS

            avatar.setVisible(!mine && !grouped);

            // REDUCE VERTICAL SPACING

            setBorder(
                    BorderFactory.createEmptyBorder(
                            grouped ? 1 : 7,
                            6,
                            grouped ? 1 : 5,
                            6
                    )
            );

            Color playerColor = readable(
                    playerColors.getOrDefault(
                            message.sender(), GOLD
                    )
            );

            avatarName = message.sender();
            avatarColor = playerColor;

            // Sender and timestamp
            senderLabel.setText(
                    mine ? "You" : message.sender()
            );

            senderLabel.setForeground(
                    mine ? GOLD : playerColor
            );

            timeLabel.setText(
                    message.time().format(TIME)
            );

            // Message content
            NoirEmojiManager.renderMessage(
                    messageLabel,
                    message.text(),
                    20
            );

            // Calculate available width
            int listWidth = list.getWidth() > 0
                    ? list.getWidth()
                    : 290;

            int availableWidth = Math.max(
                    80, listWidth - 12
            );

            int maxBubbleWidth = Math.max(
                    60,
                    Math.min(
                            (int) (availableWidth * 0.82),
                            availableWidth - (mine ? 0 : 43)
                    )
            );

            // Calculate dynamic bubble width

            FontMetrics fm = messageLabel.getFontMetrics(
                    messageLabel.getFont()
            );

            int textLength = 0;

            for (String line : message.text().split("\n", -1)) {

                textLength = Math.max(
                        textLength,
                        NoirEmojiManager.measureText(
                                line,
                                fm,
                                20
                        )
                );
            }

            int headerWidth = grouped
                    ? 0
                    : senderLabel.getPreferredSize().width
                    + timeLabel.getPreferredSize().width
                    + 6;

            int bubbleWidth = Math.min(
                    maxBubbleWidth,
                    Math.max(
                            85,
                            Math.max(textLength + 20, headerWidth)
                    )
            );

            int textWidth = Math.max(40, bubbleWidth - 20);

            // Reset previous renderer dimensions

            messageLabel.setPreferredSize(null);

            messageLabel.setSize(
                    textWidth,
                    Short.MAX_VALUE
            );

            messageLabel.getUI()
                    .getRootView(messageLabel)
                    .setSize(textWidth, Short.MAX_VALUE);

            int textHeight = Math.max(
                    16,
                    messageLabel.getPreferredSize().height
            );

            messageLabel.setPreferredSize(
                    new Dimension(textWidth, textHeight)
            );

            bubble.setPreferredSize(
                    new Dimension(bubbleWidth, textHeight + 16)
            );

            int containerHeight = textHeight
                    + (grouped ? 16 : 34);

            messageContainer.setPreferredSize(
                    new Dimension(bubbleWidth, containerHeight)
            );

            // Align messages
            JPanel alignment = new JPanel(
                    new BorderLayout(7, 0)
            );

            alignment.setOpaque(false);

            if (mine) {

                alignment.add(
                        messageContainer,
                        BorderLayout.EAST
                );

            } else {

                JPanel otherMessage =
                        new JPanel(new BorderLayout(7, 0));

                otherMessage.setOpaque(false);

                if (grouped) {

                    JPanel avatarSpacer = new JPanel();

                    avatarSpacer.setOpaque(false);

                    avatarSpacer.setPreferredSize(
                            new Dimension(36, 1)
                    );

                    otherMessage.add(
                            avatarSpacer,
                            BorderLayout.WEST
                    );

                } else {

                    otherMessage.add(
                            avatar,
                            BorderLayout.WEST
                    );
                }

                otherMessage.add(
                        messageContainer,
                        BorderLayout.CENTER
                );

                alignment.add(
                        otherMessage,
                        BorderLayout.WEST
                );
            }

            add(alignment, BorderLayout.CENTER);

            setPreferredSize(
                    new Dimension(
                            listWidth,
                            grouped
                                    ? containerHeight + 2
                                    : Math.max(44, containerHeight + 12)
                    )
            );

            setToolTipText(
                    message.sender()
                            + " · "
                            + message.time().format(TIME)
            );

            return this;
        }
    }

    private JPanel createPrivateChannelPanel(
            Map<String, Color> playerColors
    ) {

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(BACKGROUND);

        // RECIPIENT SELECTOR
        JPanel recipientPanel = new JPanel(
                new BorderLayout(8, 0)
        );

        recipientPanel.setOpaque(false);

        recipientPanel.setBorder(
                new EmptyBorder(4, 6, 4, 6)
        );

        JLabel recipientLabel = new JLabel("Recipient:");

        recipientLabel.setForeground(GOLD);
        recipientLabel.setFont(new Font("Arial", Font.BOLD, 11));

        styleRecipientSelector();

        recipientPanel.add(recipientLabel, BorderLayout.WEST);
        recipientSelector.setRenderer(
                new RecipientRenderer()
        );

        recipientSelector.setPreferredSize(
                new Dimension(150, 38)
        );

        recipientSelector.setMaximumRowCount(6);
        recipientPanel.add(recipientSelector, BorderLayout.CENTER);

        // PRIVATE MESSAGE LIST
        configureMessageList(privateList, playerColors);

        JScrollPane scroll = createChatScroll(privateList);

        // PRIVATE INPUT
        privateInput.setToolTipText("Write a private message");

        AnimatedSendButton sendButton = createSendButton();

        Runnable updateButton = () -> {

            sendButton.setEnabled(
                    recipientSelector.getSelectedItem() != null
                            && !privateInput.getText().isBlank()
            );
        };

        updatePrivateSendButton = updateButton;

        sendButton.addActionListener(e -> sendPrivateMessage(sendButton));

        privateInput.addActionListener(e -> sendPrivateMessage(sendButton));

        privateInput.getDocument().addDocumentListener(
                new DocumentListener() {

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        updateButton.run();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        updateButton.run();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        updateButton.run();
                    }
                });

        recipientSelector.addActionListener(e -> {

            if (!updatingRecipients) {

                refreshPrivateConversation();

                if (activeChannel == ChatChannel.PRIVATE) {

                    String selected = (String)
                            recipientSelector.getSelectedItem();

                    clearPrivateUnread(selected);
                }

                updateButton.run();
            }
        });

        // PRIVATE MESSAGE COMPOSER
        JPanel bottom = new JPanel(new BorderLayout(7, 0));

        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(5, 6, 6, 6));

        JPanel actionButtons = new JPanel(new GridLayout(1, 2, 6, 0));
        actionButtons.setOpaque(false);
        actionButtons.add(createEmojiButton(privateInput));
        actionButtons.add(sendButton);
        bottom.add(privateInput, BorderLayout.CENTER);
        bottom.add(actionButtons, BorderLayout.EAST);

        refreshRecipients();
        refreshPrivateConversation();

        updateButton.run();

        panel.add(recipientPanel, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private void configureMessageList(
            JList<ChatHistory.Message> list,
            Map<String, Color> playerColors
    ) {

        list.setBackground(BACKGROUND);

        list.setSelectionBackground(BACKGROUND);
        list.setSelectionForeground(TEXT);

        list.setFocusable(false);

        list.setFixedCellHeight(-1);
        list.setFixedCellWidth(-1);

        list.setBorder(new EmptyBorder(3, 0, 3, 0));

        list.setCellRenderer(
                new BubbleRenderer(
                        chat.getLocalPlayer(),
                        playerColors
                )
        );

        list.addComponentListener(
                new java.awt.event.ComponentAdapter() {

                    @Override
                    public void componentResized(
                            java.awt.event.ComponentEvent e
                    ) {

                        int width = list.getWidth();

                        if (width > 0
                                && list.getFixedCellWidth() != width) {

                            list.setFixedCellWidth(width);
                            list.revalidate();
                            list.repaint();
                        }
                    }
                });
    }

    private JScrollPane createChatScroll(JComponent component) {

        JScrollPane scroll = new JScrollPane(
                component,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);

        scroll.setBackground(BACKGROUND);
        scroll.getViewport().setBackground(BACKGROUND);

        styleScrollBar(scroll.getVerticalScrollBar());
        if (component instanceof SmoothMessageList<?> list) list.attachScrollPane(scroll);

        return scroll;
    }

    private void styleRecipientSelector() {
        recipientSelector.setPreferredSize(new Dimension(150, 34));
        recipientSelector.setMaximumRowCount(8);
        recipientSelector.setToolTipText("Select an investigator");
    }

    private void refreshRecipients() {

        String selected =
                (String) recipientSelector.getSelectedItem();

        java.util.List<String> recipients = chat.getParticipants().stream()
                .filter(player -> !Objects.equals(player, chat.getLocalPlayer()))
                .toList();
        boolean unchanged = recipientSelector.getItemCount() == recipients.size();
        for (int i = 0; unchanged && i < recipients.size(); i++) {
            unchanged = Objects.equals(recipientSelector.getItemAt(i), recipients.get(i));
        }
        if (unchanged) return;

        updatingRecipients = true;

        try {

            recipientSelector.removeAllItems();

            for (String player : chat.getParticipants()) {

                if (!Objects.equals(
                        player, chat.getLocalPlayer()
                )) {

                    recipientSelector.addItem(player);
                }
            }

            if (selected != null && recipients.contains(selected)) {
                recipientSelector.setSelectedItem(selected);
            }

            if (recipientSelector.getSelectedIndex() == -1
                    && recipientSelector.getItemCount() > 0) {

                recipientSelector.setSelectedIndex(0);
            }

        } finally {

            updatingRecipients = false;
        }

        recipientSelector.setEnabled(
                recipientSelector.getItemCount() > 0
        );
        updatePrivateSendButton.run();
    }

    private void appendPrivateMessages() {
        String recipient = (String) recipientSelector.getSelectedItem();
        if (recipient == null) return;
        java.util.List<ChatHistory.Message> history = new java.util.ArrayList<>();
        for (ChatHistory.Message message : chat.getHistory().getPrivateMessages(chat.getLocalPlayer(), recipient)) history.add(message);
        if (history.size() < privateModel.size()) { refreshPrivateConversation(); return; }
        for (int i = 0; i < privateModel.size(); i++) {
            if (!Objects.equals(privateModel.getElementAt(i), history.get(i))) { refreshPrivateConversation(); return; }
        }
        for (int i = privateModel.size(); i < history.size(); i++) privateList.appendMessage(history.get(i));
    }

    private void refreshPrivateConversation() {
        privateList.cancelAnimations();

        privateModel.clear();

        String recipient =
                (String) recipientSelector.getSelectedItem();

        if (recipient == null) {
            return;
        }

        for (ChatHistory.Message message :
                chat.getHistory().getPrivateMessages(
                        chat.getLocalPlayer(),
                        recipient
                )) {

            privateModel.addElement(message);
        }

        if (!privateModel.isEmpty()) {

            privateList.ensureIndexIsVisible(
                    privateModel.size() - 1
            );
        }
    }

    private void sendPrivateMessage(AnimatedSendButton sendButton) {

        String recipient =
                (String) recipientSelector.getSelectedItem();

        String text = privateInput.getText();

        if (recipient == null || text.isBlank()) {
            return;
        }

        try {

            chat.sendPrivate(recipient, text);

            sendButton.playSendAnimation();
            privateInput.setText("");
            privateInput.requestFocusInWindow();

        } catch (RuntimeException exception) {

            NoirMessageDialog.showMessage(this, "PRIVATE MESSAGE NOT SENT",
                    "No se pudo enviar: " + exception.getMessage(),
                    NoirMessageDialog.Type.ERROR);
        }
    }

    private JPanel createSystemChannelPanel() {

        JPanel panel = new JPanel(new BorderLayout(0, 4));

        panel.setBackground(BACKGROUND);

        systemList.setBackground(BACKGROUND);
        systemList.setFocusable(false);

        systemList.setFixedCellHeight(-1);

        systemList.setCellRenderer(
                new SystemMessageRenderer()
        );

        JScrollPane scroll = createChatScroll(systemList);

        for (ChatHistory.Message message :
                chat.getHistory().getMessages(ChatChannel.SYSTEM)) {

            systemModel.addElement(message);
        }

        JLabel readOnly = new JLabel(
                "Read-only channel",
                SwingConstants.CENTER
        );

        readOnly.setForeground(SECONDARY_TEXT);
        readOnly.setFont(new Font("Arial", Font.PLAIN, 10));

        readOnly.setBorder(new EmptyBorder(6, 0, 6, 0));

        panel.add(scroll, BorderLayout.CENTER);
        panel.add(readOnly, BorderLayout.SOUTH);

        return panel;
    }

    private static final class SystemMessageRenderer
            extends JPanel
            implements ListCellRenderer<ChatHistory.Message> {

        private final JLabel title = new JLabel("SYSTEM");

        private final JLabel time = new JLabel();

        private final JTextArea content = new JTextArea();

        public SystemMessageRenderer() {

            super(new BorderLayout(0, 5));

            setBackground(NoirTheme.CHAT_SYSTEM_BUBBLE);

            setBorder(BorderFactory.createCompoundBorder(

                    BorderFactory.createMatteBorder(
                            0, 0, 4, 0, BACKGROUND
                    ),

                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(NoirTheme.CHAT_SYSTEM_BORDER),
                            new EmptyBorder(10, 10, 10, 10))
            ));

            title.setForeground(GOLD);
            title.setFont(NoirTheme.CHAT_CHANNEL_FONT);

            time.setForeground(SECONDARY_TEXT);
            time.setFont(NoirTheme.CHAT_TIMESTAMP_FONT);

            content.setForeground(TEXT);
            content.setFont(NoirTheme.CHAT_MESSAGE_FONT);

            content.setEditable(false);
            content.setFocusable(false);
            content.setOpaque(false);

            content.setLineWrap(true);
            content.setWrapStyleWord(true);

            JPanel header = new JPanel(new BorderLayout());

            header.setOpaque(false);

            header.add(title, BorderLayout.WEST);
            header.add(time, BorderLayout.EAST);

            add(header, BorderLayout.NORTH);
            add(content, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends ChatHistory.Message> list,
                ChatHistory.Message message,
                int index,
                boolean selected,
                boolean focused
        ) {

            time.setText(
                    message.time().format(
                            DateTimeFormatter.ofPattern("HH:mm")
                    )
            );

            content.setText(message.text());

            int width = list.getWidth() > 0
                    ? list.getWidth()
                    : 280;

            content.setPreferredSize(null);

            content.setSize(
                    Math.max(50, width - 24),
                    Short.MAX_VALUE
            );

            setPreferredSize(null);

            return this;
        }
    }

    private final class RecipientRenderer
            extends JPanel
            implements ListCellRenderer<String> {

        private final JLabel nameLabel = new JLabel();

        private final JLabel unreadLabel = new JLabel();

        private String playerName = "";

        private final JComponent avatar = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                NoirAvatarRenderer.paint(
                        g,
                        playerName,
                        GOLD,
                        2,
                        2,
                        24
                );
            }
        };

        private RecipientRenderer() {

            super(new BorderLayout(8, 0));

            setOpaque(true);

            setBorder(
                    new EmptyBorder(4, 6, 4, 6)
            );

            avatar.setPreferredSize(
                    new Dimension(28, 28)
            );

            nameLabel.setFont(
                    NoirTheme.CHAT_USERNAME_FONT
            );

            nameLabel.setForeground(TEXT);

            unreadLabel.setFont(
                    new Font("Arial", Font.BOLD, 10)
            );

            unreadLabel.setForeground(GOLD);

            add(avatar, BorderLayout.WEST);

            add(nameLabel, BorderLayout.CENTER);

            add(unreadLabel, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends String> list,
                String value,
                int index,
                boolean selected,
                boolean focused
        ) {

            playerName = value == null ? "" : value;

            nameLabel.setText(
                    value == null
                            ? "Select investigator"
                            : value
            );

            int unread = getPrivateUnreadCount(value);

            unreadLabel.setText(
                    unread == 0
                            ? ""
                            : unread > 99
                            ? "99+"
                            : String.valueOf(unread)
            );

            avatar.setVisible(value != null);

            unreadLabel.setVisible(unread > 0);

            setBackground(
                    selected
                            ? NoirTheme.DARK_CRIMSON
                            : NoirTheme.PANEL
            );

            return this;
        }
    }
    public void setLocalCommandHandler(
            Predicate<String> handler
    ) {
        this.localCommandHandler =
                Objects.requireNonNull(handler);
    }

}
