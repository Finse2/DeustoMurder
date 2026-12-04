
package EasterEgg.Architect;

import java.util.Arrays;
import java.util.List;

public final class VirtualProcessor {

    public enum Register {
        A, B, C, D
    }

    public enum Opcode {
        MOV,
        ADD,
        SUB,
        XOR,
        AND,
        OR,
        NOT,
        SHL,
        SHR,
        CMP,
        JMP,
        JZ,
        JNZ,
        HLT
    }

    public record Instruction(
            Opcode opcode,
            Register destination,
            Register source,
            int immediate
    ) {

        public static Instruction register(
                Opcode opcode,
                Register destination,
                Register source
        ) {
            return new Instruction(
                    opcode, destination, source, 0
            );
        }

        public static Instruction immediate(
                Opcode opcode,
                Register destination,
                int value
        ) {
            return new Instruction(
                    opcode, destination, null, value
            );
        }

        public static Instruction jump(
                Opcode opcode,
                int address
        ) {
            return new Instruction(
                    opcode, null, null, address
            );
        }

        public static Instruction halt() {
            return new Instruction(
                    Opcode.HLT, null, null, 0
            );
        }
    }

    private final int[] registers = new int[4];

    private int programCounter;
    private boolean zeroFlag;
    private boolean halted;

    public void reset() {

        Arrays.fill(registers, 0);

        programCounter = 0;
        zeroFlag = false;
        halted = false;
    }

    public void setRegister(
            Register register,
            int value
    ) {
        registers[register.ordinal()] = value;
    }

    public int getRegister(Register register) {
        return registers[register.ordinal()];
    }

    public int getProgramCounter() {
        return programCounter;
    }

    public boolean isHalted() {
        return halted;
    }

    public boolean getZeroFlag() {
        return zeroFlag;
    }

    private int operand(Instruction instruction) {

        return instruction.source() != null
                ? getRegister(instruction.source())
                : instruction.immediate();
    }

    private void write(
            Register destination,
            int value
    ) {

        setRegister(destination, value);

        zeroFlag = value == 0;
    }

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

    public static String hexadecimal(int value) {

        return String.format("0x%08X", value);
    }
}
