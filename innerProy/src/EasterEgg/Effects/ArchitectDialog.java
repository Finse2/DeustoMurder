
package EasterEgg.Effects;

import EasterEgg.Architect.VirtualProcessor;

import ui.SoundEffect;
import ui.noir.NoirDialog;
import ui.noir.NoirActionButton;

import javax.swing.*;
import javax.swing.text.DefaultCaret;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import java.util.List;

import static EasterEgg.Architect.VirtualProcessor.Register.*;
import static EasterEgg.Architect.VirtualProcessor.Opcode.*;
import static EasterEgg.Architect.VirtualProcessor.Instruction.*;



// Solution 0x00000072



public final class ArchitectDialog extends NoirDialog {

    // =====================================================
    // TERMINAL DESIGN
    // =====================================================

    private static final Color TERMINAL_BACKGROUND =
            new Color(9, 13, 11);

    private static final Color TERMINAL_GREEN =
            new Color(101, 187, 135);

    private static final Color TERMINAL_BORDER =
            new Color(52, 90, 64);

    private static final Color TERMINAL_RED =
            new Color(190, 65, 78);

    private static final Color TERMINAL_DIM =
            new Color(100, 130, 110);

    private static final Font TERMINAL_FONT =
            new Font("Monospaced", Font.PLAIN, 13);

    private static final int BOOT_SPEED = 28;
    private static final int MESSAGE_SPEED = 20;
    private static final int TRANSMISSION_SPEED = 45;

    // =====================================================
    // PROCESSOR
    // =====================================================

    private final VirtualProcessor processor =
            new VirtualProcessor();

    private int expectedAnswer;

    private int attempts = 0;

    private boolean unlocked = false;

    // =====================================================
    // UI COMPONENTS
    // =====================================================

    private final JTextArea terminal =
            new JTextArea();

    private final JTextField answer =
            new JTextField();

    private final JLabel status =
            new JLabel("SYSTEM OFFLINE");

    private final JLabel cursor =
            new JLabel("█");

    private final TerminalTypewriter typewriter =
            new TerminalTypewriter(terminal);

    private final Timer cursorTimer =
            new Timer(
                    500,
                    event -> cursor.setVisible(
                            !cursor.isVisible()
                    )
            );

    private NoirActionButton execute;
    private NoirActionButton terminate;
    private NoirActionButton skip;

    // =====================================================
    // TERMINAL TRANSMISSIONS
    // =====================================================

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

            ARCHITECT PROTOCOL / REVISION 01
            ========================================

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

    private static final String SUCCESS_TRANSMISSION = """

            ========================================
            ACCESS GRANTED
            ========================================

            REGISTER VERIFICATION .... OK
            SECURITY OVERRIDE ........ OK
            AUTHORIZATION ............ ACCEPTED

            DECRYPTING CLASSIFIED TRANSMISSION...

            TRANSMISSION DECRYPTED.

            ========================================
            SECRET DISCOVERED: THE ARCHITECT
            ========================================

            Behind every machine lies a mind
            that refused to accept it as
            a black box.

            Every instruction has a purpose.
            Every register holds a possibility.
            Every limitation is an invitation
            to build something better.

            Understanding a system is not the
            same as knowing how to use it.

            Never stop questioning.
            Never stop learning.
            Never stop building.

                                     - Finse

            ========================================
            END OF TRANSMISSION
            ========================================
            """;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    public ArchitectDialog(Window owner) {

        super(
                owner,
                "FINSE SYSTEMS",
                "ARCHITECT PROTOCOL / REVISION 01",
                Dialog.ModalityType.APPLICATION_MODAL
        );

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

        setInputEnabled(false);

        skip.setEnabled(false);

        setSize(700, 740);

        // Start only once the window is visible.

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

    private JPanel createHeader() {

        JPanel header = new JPanel(
                new BorderLayout(10, 0)
        );

        header.setOpaque(false);

        JLabel title = new JLabel(
                "FINSE SYSTEMS // TERMINAL 01"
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

        // Automatically follow newly typed text.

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

        JLabel prompt = new JLabel(" > ");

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
    // ACTION BUTTONS
    // =====================================================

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
    // PROCESSOR INITIALIZATION
    // =====================================================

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
                            "AWAITING INPUT...",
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

                    if (onFinished != null) {

                        onFinished.run();
                    }
                }
        );
    }

    // =====================================================
    // ANSWER VERIFICATION
    // =====================================================

    private void verifyAnswer() {

        if (unlocked
                || typewriter.isTyping()
                || !execute.isEnabled()) {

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
    // INVALID INPUT
    // =====================================================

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
                () -> {

                    setInputEnabled(true);

                    setStatus(
                            "AWAITING INPUT...",
                            TERMINAL_GREEN
                    );

                    answer.requestFocusInWindow();

                    answer.selectAll();
                }
        );
    }

    // =====================================================
    // INCORRECT ANSWER
    // =====================================================

    private void rejectAnswer() {

        SoundEffect.playError();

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
                () -> {

                    setStatus(
                            "AWAITING INPUT...",
                            TERMINAL_GREEN
                    );

                    setInputEnabled(true);

                    answer.requestFocusInWindow();

                    answer.selectAll();
                }
        );
    }

    // =====================================================
    // CORRECT ANSWER
    // =====================================================

    private void unlock() {

        unlocked = true;

        setInputEnabled(false);

        SoundEffect.playSuccess();

        setStatus(
                "DECRYPTING TRANSMISSION...",
                TERMINAL_GREEN
        );

        playTransmission(
                SUCCESS_TRANSMISSION,
                TRANSMISSION_SPEED,
                () -> {

                    setStatus(
                            "ARCHITECT PROTOCOL UNLOCKED",
                            TERMINAL_GREEN
                    );

                    cursorTimer.stop();

                    cursor.setVisible(true);
                }
        );
    }

    // =====================================================
    // UI UTILITIES
    // =====================================================

    private void setInputEnabled(boolean enabled) {

        answer.setEnabled(enabled);

        answer.setEditable(enabled);

        if (execute != null) {

            execute.setEnabled(enabled);
        }
    }

    private void setStatus(
            String message,
            Color color
    ) {

        status.setText(message);

        status.setForeground(color);

        cursor.setForeground(color);
    }

    // =====================================================
    // RESOURCE CLEANUP
    // =====================================================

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
}





