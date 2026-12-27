
package EasterEgg.Effects;

import EasterEgg.Architect.VirtualProcessor;
import EasterEgg.Architect.ArchitectCommands;

import ui.SoundEffect;
import ui.noir.NoirDialog;
import ui.noir.NoirActionButton;

import javax.swing.*;
import javax.swing.text.DefaultCaret;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static EasterEgg.Architect.VirtualProcessor.Register.*;
import static EasterEgg.Architect.VirtualProcessor.Opcode.*;
import static EasterEgg.Architect.VirtualProcessor.Instruction.*;

import EasterEgg.Lore.LoreManager;
import EasterEgg.Lore.LoreCommands;
import EasterEgg.Lore.LoreDiscovery;

import java.util.Objects;
import administration.AdminService;
import app.ApplicationContext;
import java.util.Optional;

//Solution : 0X00000072

/**
 * Represents the architect dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class ArchitectDialog extends NoirDialog {

    // =====================================================
    // TERMINAL DESIGN
    // =====================================================

    /** Terminal background stored as <code>Color</code>. */
    private static final Color TERMINAL_BACKGROUND =
            new Color(9, 13, 11);

    /** Terminal green stored as <code>Color</code>. */
    private static final Color TERMINAL_GREEN =
            new Color(101, 187, 135);

    /** Terminal border stored as <code>Color</code>. */
    private static final Color TERMINAL_BORDER =
            new Color(52, 90, 64);

    /** Terminal red stored as <code>Color</code>. */
    private static final Color TERMINAL_RED =
            new Color(190, 65, 78);

    /** Terminal dim stored as <code>Color</code>. */
    private static final Color TERMINAL_DIM =
            new Color(100, 130, 110);

    /** Terminal font stored as <code>Font</code>. */
    private static final Font TERMINAL_FONT =
            new Font("Monospaced", Font.PLAIN, 13);

    /** Boot speed stored as <code>int</code>. */
    private static final int BOOT_SPEED = 28;
    /** Message speed stored as <code>int</code>. */
    private static final int MESSAGE_SPEED = 20;
    /** Transmission speed stored as <code>int</code>. */
    private static final int TRANSMISSION_SPEED = 35;
    /** Document speed stored as <code>int</code>. */
    private static final int DOCUMENT_SPEED = 5;
    /** Lore manager stored as <code>LoreManager</code>. */
    private final LoreManager loreManager;
    /** Lore commands stored as <code>LoreCommands</code>. */
    private final LoreCommands loreCommands;


    // =====================================================
    // AVAILABLE COMMANDS
    // =====================================================

    /** Available commands stored as <code>List&lt;String&gt;</code>. */
    private static final List<String> AVAILABLE_COMMANDS =
            List.of(
                    "HELP",
                    "REPORT",
                    "CREDITS",
                    "ARCHITECTS",
                    "ARCHITECT DAVID",
                    "ARCHITECT ANDRADA",
                    "ARCHITECT ANTAL",
                    "ARCHITECT LUKA",
                    "SYSTEM",
                    "STATS",
                    "HISTORY",
                    "SECRETS",
                    "FINSE",
                    "WHOAMI",
                    "ABOUT",
                    "DATE",
                    "VERSION",
                    "CLEAR",
                    "EXIT"
            );

    // =====================================================
    // PROCESSOR AND SESSION STATE
    // =====================================================

    /** Processor stored as <code>VirtualProcessor</code>. */
    private final VirtualProcessor processor =
            new VirtualProcessor();

    /** Expected answer stored as <code>int</code>. */
    private int expectedAnswer;

    /** Attempts stored as <code>int</code>. */
    private int attempts;

    /** Unlocked stored as <code>boolean</code>. */
    private boolean unlocked;

    /** Command history stored as <code>List&lt;String&gt;</code>. */
    private final List<String> commandHistory =
            new ArrayList<>();

    /** History index stored as <code>int</code>. */
    private int historyIndex;

    /** Pending command stored as <code>String</code>. */
    private String pendingCommand = "";

    // =====================================================
    // UI COMPONENTS
    // =====================================================

    /** Terminal stored as <code>JTextArea</code>. */
    private final JTextArea terminal =
            new JTextArea();

    /** Answer stored as <code>JTextField</code>. */
    private final JTextField answer =
            new JTextField();

    /** Status stored as <code>JLabel</code>. */
    private final JLabel status =
            new JLabel("SYSTEM OFFLINE");

    /** Cursor stored as <code>JLabel</code>. */
    private final JLabel cursor =
            new JLabel("█");

    /** Prompt stored as <code>JLabel</code>. */
    private final JLabel prompt =
            new JLabel(" > ");

    /** Typewriter stored as <code>TerminalTypewriter</code>. */
    private final TerminalTypewriter typewriter =
            new TerminalTypewriter(terminal);

    /** Cursor timer stored as <code>Timer</code>. */
    private final Timer cursorTimer =
            new Timer(
                    500,
                    event -> cursor.setVisible(
                            !cursor.isVisible()
                    )
            );

    /** Execute stored as <code>NoirActionButton</code>. */
    private NoirActionButton execute;
    /** Terminate stored as <code>NoirActionButton</code>. */
    private NoirActionButton terminate;
    /** Skip stored as <code>NoirActionButton</code>. */
    private NoirActionButton skip;

    // =====================================================
    // BOOT SEQUENCE
    // =====================================================

    /** Boot sequence stored as <code>String</code>. */
    private static final String BOOT_SEQUENCE = """
            FINSE SYSTEMS
            ========================================
            INITIALIZING PROCESSOR...

            ARCHITECTURE ......... 32-BIT
            MEMORY ............... OK
            ALU .................. OK
            CONTROL UNIT ......... OK
            REGISTERS ............ OK
            INSTRUCTION SET ...... LOADED
            SECURITY ............. LOCKED

            ESTABLISHING TERMINAL CONNECTION...

            CONNECTION ESTABLISHED.

            ARCHITECT ARCHIVES / REVISION 02
            ========================================

            RESTRICTED DEVELOPMENT ARCHIVES

            AUTHENTICATION REQUIRED.

            Complete the following processor challenge
            to obtain temporary archive clearance.

            INITIAL REGISTER STATE

            A = 0x00000015
            B = 0x0000002D
            C = 0x00000000
            D = 0x00000000

            PROGRAM

            00  XOR A, B
            01  SHL A, 1
            02  ADD A, 0x02
            03  HLT

            ----------------------------------------
            ENTER FINAL VALUE OF REGISTER A

            INPUT FORMAT: HEXADECIMAL
            ----------------------------------------

            """;

    // =====================================================
    // SUCCESSFUL AUTHENTICATION TRANSMISSION
    // =====================================================

    /** Success transmission stored as <code>String</code>. */
    private static final String SUCCESS_TRANSMISSION = """

            ========================================
            ACCESS GRANTED
            ========================================

            REGISTER VERIFICATION .... OK
            SECURITY OVERRIDE ........ OK
            ARCHIVE AUTHORIZATION .... ACCEPTED

            IDENTITY: UNKNOWN INVESTIGATOR
            CLEARANCE: ARCHITECT ARCHIVES

            ESTABLISHING ARCHIVE CONNECTION...

            CONNECTION ESTABLISHED.

            ========================================
            TRANSMISSION FROM THE ARCHITECTS
            ========================================

            You have reached the foundations
            of the world you inhabit.

            Every room you enter.
            Every character you encounter.
            Every rule that governs your actions.

            None of it came into existence by chance.

            Behind this world stand four individuals.

            Four minds that transformed an idea
            into a reality.

            We are the Architects.

            You have discovered our archives.

            What you learn from them is up to you.

            ========================================
            ARCHIVE ACCESS AUTHORIZED
            ========================================

            Welcome, Investigator.

            The development archives are now accessible.

            Type HELP to begin your investigation.

            """;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>ArchitectDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public ArchitectDialog(Window owner) {

        this(owner, new LoreManager());
    }

    /**
     * Creates a new <code>ArchitectDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param loreManager lore manager (<code>LoreManager</code>)
     */
    public ArchitectDialog(
            Window owner,
            LoreManager loreManager
    ) {

        super(
                owner,
                "FINSE SYSTEMS",
                "ARCHITECT ARCHIVES / REVISION 02",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        this.loreManager =
                Objects.requireNonNull(loreManager);

        this.loreCommands =
                new LoreCommands(loreManager);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        initializeProcessor();

        JPanel body = new JPanel(
                new BorderLayout(0, 12)
        );

        body.setBackground(TERMINAL_BACKGROUND);

        body.setBorder(
                BorderFactory.createEmptyBorder(
                        12, 12, 12, 12
                )
        );

        body.add(
                createHeader(),
                BorderLayout.NORTH
        );

        body.add(
                createTerminal(),
                BorderLayout.CENTER
        );

        body.add(
                createFooter(),
                BorderLayout.SOUTH
        );

        setBody(body);

        getRootPane().setDefaultButton(execute);

        initializeKeyBindings();

        setInputEnabled(false);

        skip.setEnabled(false);

        setSize(760, 740);

        addWindowListener(new WindowAdapter() {

            @Override
            public void windowOpened(WindowEvent event) {

                startBootSequence();
            }
        });
    }

    // =====================================================
    // HEADER
    // =====================================================

    /**
     * Creates the header.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createHeader() {

        JPanel header = new JPanel(
                new BorderLayout(10, 0)
        );

        header.setOpaque(false);

        JLabel title = new JLabel(
                "FINSE SYSTEMS // ARCHIVE TERMINAL 01"
        );

        title.setFont(
                new Font(
                        "Monospaced",
                        Font.BOLD,
                        14
                )
        );

        title.setForeground(TERMINAL_GREEN);

        JLabel architecture = new JLabel(
                "32-BIT ARCHITECTURE"
        );

        architecture.setFont(
                new Font(
                        "Monospaced",
                        Font.PLAIN,
                        11
                )
        );

        architecture.setForeground(TERMINAL_DIM);

        header.add(title, BorderLayout.WEST);
        header.add(architecture, BorderLayout.EAST);

        header.setBorder(
                BorderFactory.createMatteBorder(
                        0, 0, 1, 0,
                        TERMINAL_BORDER
                )
        );

        return header;
    }

    // =====================================================
    // TERMINAL DISPLAY
    // =====================================================

    /**
     * Creates the terminal.
     *
     * @return the resulting <code>JScrollPane</code> value
     */
    private JScrollPane createTerminal() {

        terminal.setEditable(false);

        terminal.setFocusable(false);

        terminal.setFont(TERMINAL_FONT);

        terminal.setForeground(TERMINAL_GREEN);

        terminal.setBackground(
                TERMINAL_BACKGROUND
        );

        terminal.setCaretColor(TERMINAL_GREEN);

        terminal.setLineWrap(true);

        terminal.setWrapStyleWord(false);

        terminal.setMargin(
                new Insets(12, 12, 12, 12)
        );

        terminal.setText("");

        DefaultCaret caret =
                (DefaultCaret) terminal.getCaret();

        caret.setUpdatePolicy(
                DefaultCaret.ALWAYS_UPDATE
        );

        JScrollPane scrollPane =
                new JScrollPane(terminal);

        scrollPane.setBackground(
                TERMINAL_BACKGROUND
        );

        scrollPane.getViewport().setBackground(
                TERMINAL_BACKGROUND
        );

        scrollPane.setBorder(
                BorderFactory.createLineBorder(
                        TERMINAL_BORDER
                )
        );

        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED
        );

        scrollPane.getVerticalScrollBar()
                .setUnitIncrement(16);

        return scrollPane;
    }

    // =====================================================
    // FOOTER
    // =====================================================

    /**
     * Creates the footer.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createFooter() {

        JPanel footer = new JPanel();

        footer.setLayout(
                new BoxLayout(
                        footer,
                        BoxLayout.Y_AXIS
                )
        );

        footer.setOpaque(false);

        JPanel inputPanel = createInputPanel();

        JPanel statusPanel = createStatusPanel();

        JPanel buttons = createButtons();

        inputPanel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        statusPanel.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        buttons.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        footer.add(inputPanel);

        footer.add(
                Box.createVerticalStrut(10)
        );

        footer.add(statusPanel);

        footer.add(
                Box.createVerticalStrut(12)
        );

        footer.add(buttons);

        return footer;
    }

    // =====================================================
    // INPUT FIELD
    // =====================================================

    /**
     * Creates the input panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createInputPanel() {

        answer.setFont(TERMINAL_FONT);

        answer.setForeground(TERMINAL_GREEN);

        answer.setBackground(
                TERMINAL_BACKGROUND
        );

        answer.setCaretColor(TERMINAL_GREEN);

        answer.setSelectionColor(
                TERMINAL_BORDER
        );

        answer.setSelectedTextColor(
                Color.WHITE
        );

        answer.setDisabledTextColor(
                TERMINAL_DIM
        );

        answer.setBorder(
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                TERMINAL_BORDER
                        ),

                        BorderFactory.createEmptyBorder(
                                10, 10, 10, 10
                        )
                )
        );

        answer.setToolTipText(
                "Enter a hexadecimal register value."
        );

        answer.addActionListener(event -> {

            if (execute != null
                    && execute.isEnabled()) {

                execute.doClick();
            }
        });

        prompt.setFont(TERMINAL_FONT);

        prompt.setForeground(TERMINAL_GREEN);

        JPanel inputPanel = new JPanel(
                new BorderLayout(5, 0)
        );

        inputPanel.setOpaque(false);

        inputPanel.add(
                prompt,
                BorderLayout.WEST
        );

        inputPanel.add(
                answer,
                BorderLayout.CENTER
        );

        return inputPanel;
    }

    // =====================================================
    // STATUS AND BLINKING CURSOR
    // =====================================================

    /**
     * Creates the status panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createStatusPanel() {

        status.setFont(TERMINAL_FONT);

        status.setForeground(TERMINAL_GREEN);

        cursor.setFont(TERMINAL_FONT);

        cursor.setForeground(TERMINAL_GREEN);

        JPanel cursorSlot = new JPanel(
                new BorderLayout()
        );

        cursorSlot.setOpaque(false);

        cursorSlot.setPreferredSize(
                new Dimension(14, 18)
        );

        cursorSlot.add(
                cursor,
                BorderLayout.CENTER
        );

        JPanel statusPanel = new JPanel(
                new BorderLayout(10, 0)
        );

        statusPanel.setOpaque(false);

        statusPanel.add(
                status,
                BorderLayout.CENTER
        );

        statusPanel.add(
                cursorSlot,
                BorderLayout.EAST
        );

        return statusPanel;
    }

    // =====================================================
    // BUTTONS
    // =====================================================

    /**
     * Creates the buttons.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createButtons() {

        terminate = new NoirActionButton(
                "Terminate",
                "Close terminal session",
                NoirActionButton.Style.SECONDARY
        );

        skip = new NoirActionButton(
                "Skip",
                "Skip transmission",
                NoirActionButton.Style.SECONDARY
        );

        execute = new NoirActionButton(
                "Execute",
                "Verify register state",
                NoirActionButton.Style.PRIMARY
        );

        terminate.addActionListener(
                event -> dispose()
        );

        skip.addActionListener(
                event -> typewriter.skip()
        );

        execute.addActionListener(
                event -> verifyAnswer()
        );

        JPanel buttons = new JPanel(
                new GridLayout(1, 3, 10, 0)
        );

        buttons.setOpaque(false);

        buttons.add(terminate);
        buttons.add(skip);
        buttons.add(execute);

        return buttons;
    }

    // =====================================================
    // KEYBOARD SHORTCUTS
    // =====================================================

    /**
     * Initializes the key bindings.
     */
    private void initializeKeyBindings() {

        answer.setFocusTraversalKeysEnabled(false);

        InputMap inputMap =
                answer.getInputMap(
                        JComponent.WHEN_FOCUSED
                );

        ActionMap actionMap =
                answer.getActionMap();

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0),
                "previousCommand"
        );

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0),
                "nextCommand"
        );

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0),
                "autocompleteCommand"
        );

        actionMap.put(
                "previousCommand",
                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            java.awt.event.ActionEvent event
                    ) {

                        previousCommand();
                    }
                }
        );

        actionMap.put(
                "nextCommand",
                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            java.awt.event.ActionEvent event
                    ) {

                        nextCommand();
                    }
                }
        );

        actionMap.put(
                "autocompleteCommand",
                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            java.awt.event.ActionEvent event
                    ) {

                        if (unlocked) {

                            autocompleteCommand();

                        } else {

                            answer.transferFocus();
                        }
                    }
                }
        );

        inputMap.put(
                KeyStroke.getKeyStroke(
                        KeyEvent.VK_TAB,
                        KeyEvent.SHIFT_DOWN_MASK
                ),
                "previousFocus"
        );

        actionMap.put(
                "previousFocus",
                new AbstractAction() {

                    @Override
                    public void actionPerformed(
                            java.awt.event.ActionEvent event
                    ) {

                        answer.transferFocusBackward();
                    }
                }
        );
    }

    // =====================================================
    // COMMAND HISTORY
    // =====================================================

    /**
     * Performs the previous command operation.
     */
    private void previousCommand() {

        if (!unlocked
                || typewriter.isTyping()
                || commandHistory.isEmpty()) {

            return;
        }

        if (historyIndex == commandHistory.size()) {

            pendingCommand = answer.getText();
        }

        if (historyIndex > 0) {

            historyIndex--;
        }

        answer.setText(
                commandHistory.get(historyIndex)
        );

        answer.setCaretPosition(
                answer.getText().length()
        );
    }

    /**
     * Performs the next command operation.
     */
    private void nextCommand() {

        if (!unlocked
                || typewriter.isTyping()
                || commandHistory.isEmpty()) {

            return;
        }

        if (historyIndex < commandHistory.size()) {

            historyIndex++;
        }

        if (historyIndex == commandHistory.size()) {

            answer.setText(pendingCommand);

        } else {

            answer.setText(
                    commandHistory.get(historyIndex)
            );
        }

        answer.setCaretPosition(
                answer.getText().length()
        );
    }

    /**
     * Performs the remember command operation.
     *
     * @param command command (<code>String</code>)
     */
    private void rememberCommand(String command) {

        if (commandHistory.isEmpty()
                || !commandHistory
                .get(commandHistory.size() - 1)
                .equalsIgnoreCase(command)) {

            commandHistory.add(command);
        }

        historyIndex = commandHistory.size();

        pendingCommand = "";
    }

    // =====================================================
    // COMMAND AUTOCOMPLETION
    // =====================================================

    /**
     * Performs the autocomplete command operation.
     */
    private void autocompleteCommand() {

        if (!unlocked
                || typewriter.isTyping()
                || !answer.isEnabled()) {

            return;
        }

        String input = answer.getText()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (input.isEmpty()) {

            return;
        }

        List<String> matches =
                loreCommands.getMatchingCommands(input);

        if (matches.isEmpty()) {

            return;
        }

        if (matches.size() == 1) {

            answer.setText(matches.get(0));

            answer.setCaretPosition(
                    answer.getText().length()
            );

            return;
        }

        String commonPrefix = matches.get(0);

        for (String match : matches) {

            while (!match.startsWith(commonPrefix)) {

                commonPrefix = commonPrefix.substring(
                        0,
                        commonPrefix.length() - 1
                );
            }
        }

        if (commonPrefix.length() > input.length()) {

            answer.setText(commonPrefix);

            answer.setCaretPosition(
                    answer.getText().length()
            );

        } else {

            terminal.append(
                    "\nAVAILABLE COMPLETIONS:\n"
            );

            for (String match : matches) {

                terminal.append(
                        "  " + match + "\n"
                );
            }

            scrollToBottom();
        }
    }

    // =====================================================
    // PROCESSOR INITIALIZATION
    // =====================================================

    /**
     * Initializes the processor.
     */
    private void initializeProcessor() {

        processor.reset();

        processor.setRegister(A, 0x15);

        processor.setRegister(B, 0x2D);

        List<VirtualProcessor.Instruction> program =
                List.of(

                        register(XOR, A, B),

                        immediate(SHL, A, 1),

                        immediate(ADD, A, 0x02),

                        halt()
                );

        processor.run(program);

        expectedAnswer =
                processor.getRegister(A);
    }

    // =====================================================
    // BOOT ANIMATION
    // =====================================================

    /**
     * Starts the boot sequence.
     */
    private void startBootSequence() {

        terminal.setText("");

        answer.setText("");

        cursorTimer.start();

        setInputEnabled(false);

        setStatus(
                "INITIALIZING SYSTEM...",
                TERMINAL_GREEN
        );

        playTransmission(
                BOOT_SEQUENCE,
                BOOT_SPEED,
                () -> {

                    setStatus(
                            "AWAITING AUTHENTICATION...",
                            TERMINAL_GREEN
                    );

                    setInputEnabled(true);

                    answer.requestFocusInWindow();
                }
        );
    }

    // =====================================================
    // TRANSMISSION MANAGEMENT
    // =====================================================

    /**
     * Performs the play transmission operation.
     *
     * @param text text (<code>String</code>)
     * @param speed speed (<code>int</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    private void playTransmission(
            String text,
            int speed,
            Runnable onFinished
    ) {

        skip.setEnabled(true);

        typewriter.type(

                text,

                speed,

                () -> {

                    skip.setEnabled(false);

                    scrollToBottom();

                    if (onFinished != null) {

                        onFinished.run();
                    }
                }
        );
    }

    // =====================================================
    // AUTHENTICATION
    // =====================================================

    /**
     * Performs the verify answer operation.
     */
    private void verifyAnswer() {

        if (typewriter.isTyping()
                || !execute.isEnabled()) {

            return;
        }

        // Once authenticated, input becomes a command.

        if (unlocked) {

            executeCommand();

            return;
        }

        String input =
                answer.getText().trim();

        try {

            if (input.startsWith("0x")
                    || input.startsWith("0X")) {

                input = input.substring(2);
            }

            if (!input.matches(
                    "[0-9a-fA-F]{1,8}"
            )) {

                throw new NumberFormatException();
            }

            int value = Integer.parseUnsignedInt(
                    input,
                    16
            );

            attempts++;

            setInputEnabled(false);

            setStatus(
                    "VERIFYING REGISTER STATE...",
                    TERMINAL_GREEN
            );

            terminal.append(
                    "\n> INPUT: "
                            + VirtualProcessor.hexadecimal(value)
                            + "\n"
            );

            if (value == expectedAnswer) {

                unlock();

            } else {

                rejectAnswer();
            }

        } catch (NumberFormatException exception) {

            invalidInput();
        }
    }

    // =====================================================
    // INVALID AUTHENTICATION INPUT
    // =====================================================

    /**
     * Performs the invalid input operation.
     */
    private void invalidInput() {

        SoundEffect.playError();

        setInputEnabled(false);

        setStatus(
                "INVALID HEXADECIMAL VALUE",
                TERMINAL_RED
        );

        playTransmission(
                """

                > ERROR: INVALID INPUT FORMAT
                > EXPECTED 32-BIT HEXADECIMAL VALUE
                > RETRY AUTHORIZED

                """,
                MESSAGE_SPEED,
                this::enableAuthenticationInput
        );
    }

    // =====================================================
    // INCORRECT AUTHENTICATION ANSWER
    // =====================================================

    /**
     * Performs the reject answer operation.
     */
    private void rejectAnswer() {

        SoundEffect.playError();

        setInputEnabled(false);

        setStatus(
                "ACCESS DENIED / ATTEMPT " + attempts,
                TERMINAL_RED
        );

        String failure = """

                > VERIFYING REGISTER STATE...
                > VERIFICATION FAILED

                ACCESS DENIED.

                ATTEMPT RECORDED: %03d

                > REGISTER VALUE INCORRECT
                > SECURITY LOCK ACTIVE
                > RETRY AUTHORIZED

                """.formatted(attempts);

        playTransmission(
                failure,
                MESSAGE_SPEED,
                this::enableAuthenticationInput
        );
    }

    /**
     * Enables the authentication input.
     */
    private void enableAuthenticationInput() {

        setStatus(
                "AWAITING AUTHENTICATION...",
                TERMINAL_GREEN
        );

        setInputEnabled(true);

        answer.requestFocusInWindow();

        answer.selectAll();
    }

    // =====================================================
    // SUCCESSFUL AUTHENTICATION
    // =====================================================



    /**
     * Performs the unlock operation.
     */
    private void unlock() {

        setInputEnabled(false);

        setStatus(
                "AUTHORIZING ARCHIVE ACCESS...",
                TERMINAL_GREEN
        );

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() {

                loreManager.discover(
                        LoreDiscovery.ARCHIVE_ACCESS
                );

                return null;
            }

            @Override
            protected void done() {

                if (!isDisplayable()) {

                    return;
                }

                try {

                    get();

                    unlocked = true;

                    SoundEffect.playSuccess();

                    playTransmission(

                            SUCCESS_TRANSMISSION,

                            TRANSMISSION_SPEED,

                            ArchitectDialog.this
                                    ::enableCommandInput
                    );

                } catch (Exception exception) {

                    utils.AppLog.error(ArchitectDialog.class, "Architect command failed.", exception);

                    unlocked = false;

                    SoundEffect.playError();

                    setStatus(

                            "AUTHORIZATION SAVE FAILED",

                            TERMINAL_RED
                    );

                    playTransmission(
                            """
    
                            AUTHORIZATION FAILED.
    
                            The processor verification succeeded,
                            but progress could not be saved.
    
                            Retry authorized.
    
                            """,

                            MESSAGE_SPEED,

                            ArchitectDialog.this
                                    ::enableAuthenticationInput
                    );
                }
            }

        }.execute();
    }



    // =====================================================
    // COMMAND EXECUTION
    // =====================================================

    /**
     * Executes the command.
     */
    private void executeCommand() {

        if (!unlocked
                || typewriter.isTyping()
                || !execute.isEnabled()) {

            return;
        }

        String command = answer.getText().trim();

        if (command.isBlank()) {

            return;
        }

        rememberCommand(command);

        answer.setText("");

        String normalized =
                command.toUpperCase(Locale.ROOT);

        setInputEnabled(false);

        // CLEAR COMMAND

        if (normalized.equals("CLEAR")) {

            clearTerminal();

            return;
        }

        // DISPLAY COMMAND

        terminal.append(
                "\n"
                        + ArchitectCommands.PROMPT
                        + " "
                        + command
                        + "\n"
        );

        scrollToBottom();

        // EXIT COMMAND

        if (normalized.equals("EXIT")) {

            terminateSession();

            return;
        }

        if (normalized.equals("ROOT")) {

            openRootTerminal();

            return;
        }

        // STANDARD ARCHIVE COMMAND

        setStatus(
                "RETRIEVING ARCHIVE RECORD...",
                TERMINAL_GREEN
        );


        new SwingWorker<String, Void>() {

            @Override
            protected String doInBackground() {

                return loreCommands.execute(command);
            }

            @Override
            protected void done() {

                if (!isDisplayable()) {

                    return;
                }

                try {

                    String response = get();

                    int speed = response.length() > 1000

                            ? DOCUMENT_SPEED

                            : MESSAGE_SPEED;

                    playTransmission(

                            response + "\n",

                            speed,

                            ArchitectDialog.this
                                    ::enableCommandInput
                    );

                } catch (Exception exception) {

                    utils.AppLog.error(ArchitectDialog.class, "Architect command failed.", exception);

                    SoundEffect.playError();

                    setStatus(
                            "ARCHIVE OPERATION FAILED",
                            TERMINAL_RED
                    );

                    playTransmission(
                            """
        
                            ARCHIVE OPERATION FAILED.
        
                            The requested operation could not
                            be completed.
        
                            Please retry the command.
        
                            """,

                            MESSAGE_SPEED,

                            ArchitectDialog.this
                                    ::enableCommandInput
                    );
                }
            }

        }.execute();

    }

    // =====================================================
    // DEVELOPER ARCHIVE INPUT
    // =====================================================

    /**
     * Enables the command input.
     */
    private void enableCommandInput() {

        answer.setText("");

        prompt.setText(
                ArchitectCommands.PROMPT + " "
        );

        answer.setToolTipText(
                "Enter an archive command. "
                        + "HELP for assistance. "
                        + "Up/Down for history. "
                        + "Tab for autocomplete."
        );

        execute.setText("Execute command");

        setStatus(
                "ARCHIVE ACCESS / AWAITING COMMAND",
                TERMINAL_GREEN
        );

        setInputEnabled(true);

        if (!cursorTimer.isRunning()) {

            cursorTimer.start();
        }

        scrollToBottom();

        answer.requestFocusInWindow();
    }

    // =====================================================
    // CLEAR TERMINAL
    // =====================================================

    /**
     * Clears the terminal.
     */
    private void clearTerminal() {

        terminal.setText(
                """
                FINSE SYSTEMS
                ARCHITECT ARCHIVES / REVISION 02
                ========================================

                IDENTITY: UNKNOWN INVESTIGATOR
                CLEARANCE: ARCHIVE ACCESS

                ARCHIVE ACCESS AUTHORIZED.

                Type HELP to list available commands.

                """
        );

        enableCommandInput();
    }

    // =====================================================
    // TERMINATE SESSION
    // =====================================================

    /**
     * Performs the terminate session operation.
     */
    private void terminateSession() {

        setInputEnabled(false);

        setStatus(
                "TERMINATING SESSION...",
                TERMINAL_GREEN
        );

        playTransmission(
                """

                > CLOSING DEVELOPMENT ARCHIVES...
                > REVOKING SESSION CLEARANCE...
                > TERMINATING CONNECTION...

                CONNECTION CLOSED.

                Goodbye, Investigator.

                The Architects will be watching.

                """,
                MESSAGE_SPEED,
                this::dispose
        );
    }

    // =====================================================
    // UI UTILITIES
    // =====================================================

    /**
     * Sets the input enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    private void setInputEnabled(boolean enabled) {

        answer.setEnabled(enabled);

        answer.setEditable(enabled);

        if (execute != null) {

            execute.setEnabled(enabled);
        }
    }

    /**
     * Sets the status.
     *
     * @param message message (<code>String</code>)
     * @param color color (<code>Color</code>)
     */
    private void setStatus(
            String message,
            Color color
    ) {

        status.setText(message);

        status.setForeground(color);

        cursor.setForeground(color);
    }

    /**
     * Performs the scroll to bottom operation.
     * Delegates to <code>terminal.setCaretPosition</code>.
     */
    private void scrollToBottom() {

        terminal.setCaretPosition(
                terminal.getDocument().getLength()
        );
    }

    // =====================================================
    // RESOURCE CLEANUP
    // =====================================================

    /**
     * Performs the dispose operation.
     */
    @Override
    public void dispose() {

        if (typewriter != null) {

            typewriter.close();
        }

        if (cursorTimer != null) {

            cursorTimer.stop();
        }

        super.dispose();
    }


    /**
     * Opens the root terminal.
     */
    private void openRootTerminal() {

        if (!loreManager.hasDiscovered(
                LoreDiscovery.PERSONNEL_000
        )) {

            SoundEffect.playError();

            playTransmission(
                    """
    
                    COMMAND NOT RECOGNIZED.
    
                    """,
                    MESSAGE_SPEED,
                    this::enableCommandInput
            );

            return;
        }

        ApplicationContext context =
                ApplicationContext.getInstance();

        Optional<AdminService> adminService =
                context.isInitialized()

                        ? context.getAdminService()

                        : Optional.empty();

        if (adminService.isEmpty()) {

            SoundEffect.playError();

            playTransmission(
                    """
    
                    ========================================
                    RESTRICTED ADMINISTRATIVE INTERFACE
                    ========================================
    
                    PERSONNEL RECORD: 000
    
                    ADMINISTRATIVE SERVICE UNAVAILABLE.
    
                    This installation has not provisioned
                    a local administrative account.
    
                    SESSION CLEARANCE: ARCHIVE READ ONLY
    
                    ========================================
                    """,
                    MESSAGE_SPEED,
                    this::enableCommandInput
            );

            return;
        }

        try {

            RootTerminalDialog rootTerminal =
                    new RootTerminalDialog(
                            this,
                            adminService.get()
                    );

            rootTerminal.open();

        } finally {

            if (isDisplayable()) {

                enableCommandInput();
            }
        }
    }

}
