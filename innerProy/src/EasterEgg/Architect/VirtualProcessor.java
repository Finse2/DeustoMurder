
package EasterEgg.Architect;

import java.util.Arrays;
import java.util.List;

/**
 * Represents the virtual processor.
 */
public final class VirtualProcessor {

    /**
     * Enumerates the supported register.
     */
    public enum Register {
        /** Enumeration value for a. */
        A, /** Enumeration value for b. */ B, /** Enumeration value for c. */ C, /** Enumeration value for d. */ D
    }

    /**
     * Enumerates the supported opcode.
     */
    public enum Opcode {
        /** Enumeration value for mov. */
        MOV,
        /** Enumeration value for add. */
        ADD,
        /** Enumeration value for sub. */
        SUB,
        /** Enumeration value for xor. */
        XOR,
        /** Enumeration value for and. */
        AND,
        /** Enumeration value for or. */
        OR,
        /** Enumeration value for not. */
        NOT,
        /** Enumeration value for shl. */
        SHL,
        /** Enumeration value for shr. */
        SHR,
        /** Enumeration value for cmp. */
        CMP,
        /** Enumeration value for jmp. */
        JMP,
        /** Enumeration value for jz. */
        JZ,
        /** Enumeration value for jnz. */
        JNZ,
        /** Enumeration value for hlt. */
        HLT
    }

    /**
     * Represents the data record for instruction.
     * @param opcode opcode (<code>Opcode</code>)
     * @param destination destination (<code>Register</code>)
     * @param source source (<code>Register</code>)
     * @param immediate immediate (<code>int</code>)
     */
    public record Instruction(
            Opcode opcode,
            Register destination,
            Register source,
            int immediate
    ) {

        /**
         * Registers the value or state handled by this method.
         *
         * @param opcode opcode (<code>Opcode</code>)
         * @param destination destination (<code>Register</code>)
         * @param source source (<code>Register</code>)
         * @return the resulting <code>Instruction</code> value
         */
        public static Instruction register(
                Opcode opcode,
                Register destination,
                Register source
        ) {
            return new Instruction(
                    opcode, destination, source, 0
            );
        }

        /**
         * Returns the result of the immediate operation.
         *
         * @param opcode opcode (<code>Opcode</code>)
         * @param destination destination (<code>Register</code>)
         * @param value value (<code>int</code>)
         * @return the resulting <code>Instruction</code> value
         */
        public static Instruction immediate(
                Opcode opcode,
                Register destination,
                int value
        ) {
            return new Instruction(
                    opcode, destination, null, value
            );
        }

        /**
         * Returns the result of the jump operation.
         *
         * @param opcode opcode (<code>Opcode</code>)
         * @param address address (<code>int</code>)
         * @return the resulting <code>Instruction</code> value
         */
        public static Instruction jump(
                Opcode opcode,
                int address
        ) {
            return new Instruction(
                    opcode, null, null, address
            );
        }

        /**
         * Returns the result of the halt operation.
         *
         * @return the resulting <code>Instruction</code> value
         */
        public static Instruction halt() {
            return new Instruction(
                    Opcode.HLT, null, null, 0
            );
        }
    }

    /** Registers stored as <code>int[]</code>. */
    private final int[] registers = new int[4];

    /** Program counter stored as <code>int</code>. */
    private int programCounter;
    /** Zero flag stored as <code>boolean</code>. */
    private boolean zeroFlag;
    /** Halted stored as <code>boolean</code>. */
    private boolean halted;

    /**
     * Resets the value or state handled by this method.
     */
    public void reset() {

        Arrays.fill(registers, 0);

        programCounter = 0;
        zeroFlag = false;
        halted = false;
    }

    /**
     * Sets the register.
     *
     * @param register register (<code>Register</code>)
     * @param value value (<code>int</code>)
     */
    public void setRegister(
            Register register,
            int value
    ) {
        registers[register.ordinal()] = value;
    }

    /**
     * Returns the register.
     *
     * @param register register (<code>Register</code>)
     * @return the register
     */
    public int getRegister(Register register) {
        return registers[register.ordinal()];
    }

    /**
     * Returns the program counter.
     * Reads <code>programCounter</code>.
     *
     * @return the program counter
     */
    public int getProgramCounter() {
        return programCounter;
    }

    /**
     * Reports whether halted applies.
     * Reads <code>halted</code>.
     *
     * @return whether halted applies
     */
    public boolean isHalted() {
        return halted;
    }

    /**
     * Returns the zero flag.
     * Reads <code>zeroFlag</code>.
     *
     * @return the zero flag
     */
    public boolean getZeroFlag() {
        return zeroFlag;
    }

    /**
     * Returns the result of the operand operation.
     *
     * @param instruction instruction (<code>Instruction</code>)
     * @return the resulting <code>int</code> value
     */
    private int operand(Instruction instruction) {

        return instruction.source() != null
                ? getRegister(instruction.source())
                : instruction.immediate();
    }

    /**
     * Writes the value or state handled by this method.
     *
     * @param destination destination (<code>Register</code>)
     * @param value value (<code>int</code>)
     */
    private void write(
            Register destination,
            int value
    ) {

        setRegister(destination, value);

        zeroFlag = value == 0;
    }

    /**
     * Executes the value or state handled by this method.
     *
     * @param instruction instruction (<code>Instruction</code>)
     */
    public void execute(Instruction instruction) {

        if (halted) {
            return;
        }

        Register destination = instruction.destination();

        int value = operand(instruction);

        int current = destination == null
                ? 0
                : getRegister(destination);

        programCounter++;

        switch (instruction.opcode()) {

            case MOV -> write(destination, value);

            case ADD -> write(
                    destination, current + value
            );

            case SUB -> write(
                    destination, current - value
            );

            case XOR -> write(
                    destination, current ^ value
            );

            case AND -> write(
                    destination, current & value
            );

            case OR -> write(
                    destination, current | value
            );

            case NOT -> write(
                    destination, ~current
            );

            case SHL -> write(
                    destination, current << value
            );

            case SHR -> write(
                    destination, current >>> value
            );

            case CMP -> zeroFlag = current == value;

            case JMP -> programCounter = value;

            case JZ -> {

                if (zeroFlag) {
                    programCounter = value;
                }
            }

            case JNZ -> {

                if (!zeroFlag) {
                    programCounter = value;
                }
            }

            case HLT -> halted = true;
        }
    }

    /**
     * Runs the task implemented by this object.
     *
     * @param program program (<code>List&lt;Instruction&gt;</code>)
     */
    public void run(List<Instruction> program) {

        int cycles = 0;

        while (!halted) {

            if (programCounter < 0
                    || programCounter >= program.size()) {

                throw new IllegalStateException(
                        "Invalid program counter."
                );
            }

            if (++cycles > 10000) {

                throw new IllegalStateException(
                        "CPU cycle limit exceeded."
                );
            }

            execute(program.get(programCounter));
        }
    }

    /**
     * Returns the result of the hexadecimal operation.
     * Delegates to <code>String.format</code>.
     *
     * @param value value (<code>int</code>)
     * @return the resulting <code>String</code> value
     */
    public static String hexadecimal(int value) {

        return String.format("0x%08X", value);
    }
}
