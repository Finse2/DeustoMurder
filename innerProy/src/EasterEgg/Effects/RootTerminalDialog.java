
package EasterEgg.Effects;

import administration.AdminService;

import administration.authentication.AdminSession;

import administration.commands.AdminCommand;
import administration.commands.AdminCommandContext;
import administration.commands.AdminCommandManager;
import administration.commands.AdminCommandResult;

import ui.noir.NoirDialog;
import ui.SoundEffect;

import javax.swing.*;
import javax.swing.text.DefaultCaret;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.time.Instant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class RootTerminalDialog extends NoirDialog {

    // =====================================================
    // TERMINAL DESIGN
    // =====================================================

    private static final Color BACKGROUND =
            new Color(15, 8, 10);

    private static final Color SURFACE =
            new Color(30, 13, 17);

    private static final Color RED =
            new Color(213, 92, 112);

    private static final Color TEXT =
            new Color(227, 135, 145);

    private static final Color BORDER =
            new Color(128, 48, 63);

    private static final Font TERMINAL_FONT =
            new Font("Monospaced", Font.PLAIN, 13);

    private static final String PROMPT =
            "root@creation:~# ";

    private static final String BOOT_SEQUENCE = """

            ============================================
            FINSE SYSTEMS
            ROOT TERMINAL / PROTOCOL 000
            ============================================

            INITIALIZING ADMINISTRATIVE SUBSYSTEM...
            LOADING ACCESS CONTROL PROTOCOL...
            VERIFYING SYSTEM INTEGRITY...

            LOCAL ADMINISTRATIVE INTERFACE READY.

            IDENTITY REQUIRED.

            ACCOUNT DESIGNATION: ARCHITECT 000

            Knowledge is not permission.

            AWAITING CREDENTIALS...

            """;

    // =====================================================
    // ADMINISTRATIVE STATE
    // =====================================================

    private final AdminService service;

    private final AdminCommandManager commands;

    private final UUID contextId;

    private AdminSession session;

    private AdminCommandContext commandContext;

    private List<String> availableCommands = List.of();

    private boolean busy;

    private boolean closing;

    // =====================================================
    // COMMAND HISTORY
    // =====================================================

    private final List<String> history =
            new ArrayList<>();

    private int historyIndex;

    private String pendingCommand = "";

    // =====================================================
    // INTERFACE COMPONENTS
    // =====================================================

    private final JTextArea terminal =
            new JTextArea();

    private final JTextField accountField =
            new JTextField("000");

    private final JPasswordField passwordField =
            new JPasswordField();

    private final JTextField commandField =
            new JTextField();

    private final JLabel status =
            new JLabel("SYSTEM OFFLINE");

    private final JButton submitButton =
            new JButton("Authenticate");

    private final JButton skipButton =
            new JButton("Skip");

    private final JButton closeButton =
            new JButton("Terminate");

    private final CardLayout inputLayout =
            new CardLayout();

    private final JPanel inputCards =
            new JPanel(inputLayout);

    private final TerminalTypewriter typewriter =
            new TerminalTypewriter(terminal);

    private final Timer sessionTimer =
            new Timer(1000, event -> checkExpiration());

    private record LoginResult(
            AdminSession session,
            List<String> availableCommands
    ) {}

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    public RootTerminalDialog(
            Window owner,
            AdminService service
    ) {

        super(
                owner,
                "FINSE SYSTEMS",
                "ROOT TERMINAL / PROTOCOL 000",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        this.service = Objects.requireNonNull(service);

        this.commands = new AdminCommandManager(service);

        this.contextId = service.openContext();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel body = new JPanel(
                new BorderLayout(0, 12)
        );

        body.setBackground(BACKGROUND);

        body.setBorder(
                BorderFactory.createEmptyBorder(
                        12, 12, 12, 12
                )
        );

        body.add(createHeader(), BorderLayout.NORTH);

        body.add(createTerminal(), BorderLayout.CENTER);

        body.add(createFooter(), BorderLayout.SOUTH);

        setBody(body);

        getRootPane().setDefaultButton(submitButton);

        installKeyBindings();

        setSize(780, 700);

        showLogin();

        setStatus("INITIALIZING ROOT TERMINAL...");

        transmit(BOOT_SEQUENCE, this::ready);

        sessionTimer.start();
    }

    // =====================================================
    // HEADER
    // =====================================================

    private JComponent createHeader() {

        JPanel header = new JPanel(
                new BorderLayout()
        );

        header.setBackground(BACKGROUND);

        JLabel title = new JLabel(
                "FINSE SYSTEMS // ADMINISTRATIVE INTERFACE"
        );

        title.setFont(
                new Font("Monospaced", Font.BOLD, 13)
        );

        title.setForeground(RED);

        JLabel revision = new JLabel("REV. 000");

        revision.setFont(TERMINAL_FONT);

        revision.setForeground(TEXT);

        header.add(title, BorderLayout.WEST);

        header.add(revision, BorderLayout.EAST);

        return header;
    }

    // =====================================================
    // TERMINAL OUTPUT
    // =====================================================

    private JComponent createTerminal() {

        terminal.setEditable(false);

        terminal.setBackground(BACKGROUND);

        terminal.setForeground(TEXT);

        terminal.setCaretColor(RED);

        terminal.setFont(TERMINAL_FONT);

        terminal.setLineWrap(true);

        terminal.setWrapStyleWord(false);

        terminal.setMargin(
                new Insets(12, 12, 12, 12)
        );

        DefaultCaret caret =
                (DefaultCaret) terminal.getCaret();

        caret.setUpdatePolicy(
                DefaultCaret.ALWAYS_UPDATE
        );

        JScrollPane scroll = new JScrollPane(terminal);

        scroll.setBorder(
                BorderFactory.createLineBorder(BORDER)
        );

        scroll.setHorizontalScrollBarPolicy(
                ScrollPaneConstants
                        .HORIZONTAL_SCROLLBAR_NEVER
        );

        scroll.getVerticalScrollBar()
                .setUnitIncrement(16);

        return scroll;
    }

    // =====================================================
    // FOOTER
    // =====================================================

    private JComponent createFooter() {

        JPanel footer = new JPanel();

        footer.setLayout(
                new BoxLayout(footer, BoxLayout.Y_AXIS)
        );

        footer.setBackground(BACKGROUND);

        inputCards.setBackground(BACKGROUND);

        inputCards.add(
                createLoginPanel(),
                "LOGIN"
        );

        inputCards.add(
                createCommandPanel(),
                "COMMAND"
        );

        status.setFont(TERMINAL_FONT);

        status.setForeground(RED);

        JPanel buttons = new JPanel(
                new GridLayout(1, 3, 10, 0)
        );

        buttons.setBackground(BACKGROUND);

        styleButton(submitButton);
        styleButton(skipButton);
        styleButton(closeButton);

        submitButton.addActionListener(
                event -> submit()
        );

        skipButton.addActionListener(
                event -> typewriter.skip()
        );

        closeButton.addActionListener(
                event -> dispose()
        );

        buttons.add(closeButton);

        buttons.add(skipButton);

        buttons.add(submitButton);

        footer.add(inputCards);

        footer.add(Box.createVerticalStrut(10));

        footer.add(status);

        footer.add(Box.createVerticalStrut(10));

        footer.add(buttons);

        return footer;
    }

    private JComponent createLoginPanel() {

        JPanel panel = new JPanel(
                new GridLayout(2, 2, 8, 8)
        );

        panel.setBackground(BACKGROUND);

        styleInput(accountField);
        styleInput(passwordField);

        panel.add(createLabel("ACCOUNT ID"));

        panel.add(accountField);

        panel.add(createLabel("PASSWORD"));

        panel.add(passwordField);

        passwordField.addActionListener(
                event -> submit()
        );

        return panel;
    }

    private JComponent createCommandPanel() {

        JPanel panel = new JPanel(
                new BorderLayout(8, 0)
        );

        panel.setBackground(BACKGROUND);

        styleInput(commandField);

        panel.add(
                createLabel(PROMPT),
                BorderLayout.WEST
        );

        panel.add(
                commandField,
                BorderLayout.CENTER
        );

        commandField.addActionListener(
                event -> submit()
        );

        return panel;
    }

    private JLabel createLabel(String text) {

        JLabel label = new JLabel(text);

        label.setFont(TERMINAL_FONT);

        label.setForeground(RED);

        return label;
    }

    private void styleInput(JTextField field) {

        field.setBackground(SURFACE);

        field.setForeground(TEXT);

        field.setCaretColor(RED);

        field.setFont(TERMINAL_FONT);

        field.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(BORDER),

                        BorderFactory.createEmptyBorder(
                                8, 8, 8, 8
                        )
                )
        );
    }

    private void styleButton(JButton button) {

        button.setBackground(SURFACE);

        button.setForeground(TEXT);

        button.setFont(TERMINAL_FONT);

        button.setFocusPainted(false);

        button.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(BORDER),

                        BorderFactory.createEmptyBorder(
                                10, 8, 10, 8
                        )
                )
        );

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );
    }

    // =====================================================
    // INPUT MANAGEMENT
    // =====================================================

    private void submit() {

        if (busy || closing || typewriter.isTyping()) {

            return;
        }

        if (session == null) {

            authenticate();

        } else {

            executeCommand();
        }
    }

    private void setBusy(boolean busy) {

        this.busy = busy;

        boolean loginMode = session == null;

        accountField.setEnabled(
                !busy && loginMode
        );

        passwordField.setEnabled(
                !busy && loginMode
        );

        commandField.setEnabled(
                !busy && !loginMode
        );

        submitButton.setEnabled(!busy);
    }

    private void setStatus(String message) {

        status.setText(message);
    }

    private void ready() {

        if (closing) {

            return;
        }

        skipButton.setEnabled(false);

        setBusy(false);

        if (session == null) {

            setStatus("AWAITING AUTHENTICATION");

            passwordField.requestFocusInWindow();

        } else {

            setStatus("ADMINISTRATIVE SESSION ACTIVE");

            commandField.requestFocusInWindow();
        }
    }

    // =====================================================
    // AUTHENTICATION
    // =====================================================

    private void authenticate() {

        String accountId =
                accountField.getText().strip();

        char[] password =
                passwordField.getPassword();

        passwordField.setText("");

        if (accountId.isBlank()
                || password.length == 0) {

            Arrays.fill(password, '\0');

            SoundEffect.playError();

            setStatus("ACCOUNT AND PASSWORD REQUIRED");

            return;
        }

        setBusy(true);

        setStatus("VERIFYING ADMINISTRATIVE IDENTITY...");

        new SwingWorker<Optional<LoginResult>, Void>() {

            @Override
            protected Optional<LoginResult> doInBackground() {

                try {

                    Optional<AdminSession> authenticated =
                            service.login(
                                    accountId,
                                    password,
                                    contextId
                            );

                    if (authenticated.isEmpty()) {

                        return Optional.empty();
                    }

                    AdminSession issued =
                            authenticated.get();

                    try {

                        AdminCommandContext context =
                                AdminCommandContext
                                        .fromSession(issued);

                        List<String> available =
                                commands
                                        .getAvailableCommands(context)
                                        .stream()
                                        .map(AdminCommand::name)
                                        .toList();

                        return Optional.of(
                                new LoginResult(
                                        issued,
                                        available
                                )
                        );

                    } catch (RuntimeException exception) {

                        service.logout(
                                issued.getToken(),
                                contextId
                        );

                        throw exception;
                    }

                } finally {

                    Arrays.fill(password, '\0');
                }
            }

            @Override
            protected void done() {

                if (closing || !isDisplayable()) {

                    return;
                }

                try {

                    Optional<LoginResult> result = get();

                    if (result.isEmpty()) {

                        authenticationFailed();

                        return;
                    }

                    LoginResult login = result.get();

                    session = login.session();

                    commandContext =
                            AdminCommandContext
                                    .fromSession(session);

                    availableCommands =
                            login.availableCommands();

                    history.clear();

                    historyIndex = 0;

                    pendingCommand = "";

                    inputLayout.show(
                            inputCards,
                            "COMMAND"
                    );

                    submitButton.setText("Execute");

                    SoundEffect.playSuccess();

                    terminal.setText("");

                    transmit(
                            """

                            ========================================
                            ADMINISTRATIVE SESSION ESTABLISHED
                            ========================================

                            CREDENTIALS VERIFIED.
                            AUTHORITY CONFIRMED.

                            Welcome back, Architect.

                            GAME CONTROL: NOT CONNECTED

                            Type HELP to display commands.

                            """,
                            RootTerminalDialog.this::ready
                    );

                } catch (Exception exception) {

                    authenticationFailed();
                }
            }

        }.execute();
    }

    private void authenticationFailed() {

        SoundEffect.playError();

        setStatus("ACCESS DENIED");

        transmit(
                """

                > AUTHENTICATION FAILED.

                Invalid credentials or authentication
                temporarily unavailable.

                Retry authorized when permitted.

                """,
                this::ready
        );
    }

    // =====================================================
    // COMMAND EXECUTION
    // =====================================================

    private void executeCommand() {

        String command =
                commandField.getText().strip();

        if (command.isBlank()) {

            return;
        }

        rememberCommand(command);

        commandField.setText("");

        terminal.append(
                "\n" + PROMPT + command + "\n"
        );

        AdminCommandContext requestContext =
                commandContext;

        setBusy(true);

        setStatus("EXECUTING ADMINISTRATIVE COMMAND...");

        new SwingWorker<AdminCommandResult, Void>() {

            @Override
            protected AdminCommandResult doInBackground() {

                return commands.execute(
                        command,
                        requestContext
                );
            }

            @Override
            protected void done() {

                if (closing || !isDisplayable()) {

                    return;
                }

                try {

                    handleResult(get());

                } catch (Exception exception) {

                    SoundEffect.playError();

                    transmit(
                            "\nCOMMAND EXECUTION FAILED.\n",
                            RootTerminalDialog.this::ready
                    );
                }
            }

        }.execute();
    }

    private void handleResult(
            AdminCommandResult result
    ) {

        if (!result.success()) {

            SoundEffect.playError();
        }

        switch (result.action()) {

            case NONE -> transmit(
                    result.output() + "\n",
                    this::ready
            );

            case CLEAR -> {

                terminal.setText("");

                ready();
            }

            case LOGOUT, REAUTHENTICATE -> {

                showLogin();

                transmit(
                        result.output(),
                        this::ready
                );
            }

            case CLOSE -> transmit(
                    result.output(),
                    this::dispose
            );
        }
    }

    // =====================================================
    // TERMINAL ANIMATION
    // =====================================================

    private void transmit(
            String output,
            Runnable onFinished
    ) {

        setBusy(true);

        // Large audit reports are displayed immediately
        // rather than animated character by character.

        if (output.length() > 2000) {

            terminal.append(output);

            terminal.setCaretPosition(
                    terminal.getDocument().getLength()
            );

            onFinished.run();

            return;
        }

        skipButton.setEnabled(true);

        int speed = output.length() > 600 ? 5 : 15;

        typewriter.type(
                output,
                speed,
                () -> {

                    skipButton.setEnabled(false);

                    if (!closing) {

                        onFinished.run();
                    }
                }
        );
    }

    // =====================================================
    // SESSION MANAGEMENT
    // =====================================================

    private void showLogin() {

        session = null;

        commandContext = null;

        availableCommands = List.of();

        history.clear();

        historyIndex = 0;

        pendingCommand = "";

        terminal.setText("");

        passwordField.setText("");

        commandField.setText("");

        inputLayout.show(
                inputCards,
                "LOGIN"
        );

        submitButton.setText("Authenticate");

        ready();
    }

    private void checkExpiration() {

        if (closing || busy || session == null) {

            return;
        }

        if (session.isExpired(Instant.now())) {

            showLogin();

            terminal.append(
                    "\nSESSION EXPIRED.\n"
                            + "Authentication required.\n"
            );
        }
    }

    // =====================================================
    // COMMAND HISTORY
    // =====================================================

    private void rememberCommand(String command) {

        if (history.isEmpty()

                || !history.getLast()
                .equalsIgnoreCase(command)) {

            history.add(command);
        }

        if (history.size() > 100) {

            history.removeFirst();
        }

        historyIndex = history.size();

        pendingCommand = "";
    }

    private void previousCommand() {

        if (busy || history.isEmpty()) {

            return;
        }

        if (historyIndex == history.size()) {

            pendingCommand =
                    commandField.getText();
        }

        historyIndex = Math.max(
                0,
                historyIndex - 1
        );

        commandField.setText(
                history.get(historyIndex)
        );
    }

    private void nextCommand() {

        if (busy || history.isEmpty()) {

            return;
        }

        historyIndex = Math.min(
                history.size(),
                historyIndex + 1
        );

        commandField.setText(

                historyIndex == history.size()

                        ? pendingCommand

                        : history.get(historyIndex)
        );
    }

    // =====================================================
    // AUTOCOMPLETION
    // =====================================================

    private void autocomplete() {

        if (busy || session == null) {

            return;
        }

        String prefix = commandField.getText()

                .strip()

                .toUpperCase(Locale.ROOT);

        List<String> matches = availableCommands

                .stream()

                .filter(name -> name.startsWith(prefix))

                .toList();

        if (matches.size() == 1) {

            commandField.setText(matches.getFirst());

        } else if (!matches.isEmpty()) {

            terminal.append(
                    "\n" + String.join("  ", matches) + "\n"
            );
        }
    }

    private void installKeyBindings() {

        commandField.setFocusTraversalKeysEnabled(false);

        bind("UP", "previous", this::previousCommand);

        bind("DOWN", "next", this::nextCommand);

        bind("TAB", "complete", this::autocomplete);

        bind(
                "shift TAB",
                "previousFocus",
                commandField::transferFocusBackward
        );
    }

    private void bind(
            String key,
            String name,
            Runnable action
    ) {

        commandField.getInputMap().put(
                KeyStroke.getKeyStroke(key),
                name
        );

        commandField.getActionMap().put(
                name,
                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            ActionEvent event
                    ) {

                        action.run();
                    }
                }
        );
    }

    // =====================================================
    // RESOURCE CLEANUP
    // =====================================================

    @Override
    public void dispose() {

        if (closing) {

            return;
        }

        closing = true;

        sessionTimer.stop();

        typewriter.close();

        passwordField.setText("");

        commandField.setText("");

        terminal.setText("");

        history.clear();

        pendingCommand = "";

        availableCommands = List.of();

        session = null;

        commandContext = null;

        // Close the context without blocking Swing.
        // If authentication is currently running,
        // AdminService serializes these operations.

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() {

                service.closeContext(contextId);

                return null;
            }

        }.execute();

        super.dispose();
    }
}
