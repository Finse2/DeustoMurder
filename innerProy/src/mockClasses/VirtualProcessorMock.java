
package mockClasses;

import EasterEgg.Architect.VirtualProcessor;
import java.util.List;

import static EasterEgg.Architect.VirtualProcessor.Register.*;
import static EasterEgg.Architect.VirtualProcessor.Opcode.*;
import static EasterEgg.Architect.VirtualProcessor.Instruction.*;

/**
 * Represents the virtual processor mock.
 */
public class VirtualProcessorMock {

    /**
     * Entry point for <code>VirtualProcessorMock</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        System.out.println(
                "=== VIRTUAL PROCESSOR TEST ==="
        );

        VirtualProcessor cpu = new VirtualProcessor();

        cpu.setRegister(A, 0x15);
        cpu.setRegister(B, 0x2D);

        cpu.run(List.of(
                register(XOR, A, B),
                immediate(SHL, A, 1),
                immediate(ADD, A, 0x02),
                halt()
        ));

        if (cpu.getRegister(A) != 0x72) {

            throw new AssertionError(
                    "Incorrect register value."
            );
        }

        if (!cpu.isHalted()) {

            throw new AssertionError(
                    "Processor failed to halt."
            );
        }

        System.out.println(
                "[PASS] Register verification"
        );

        System.out.println(
                "[PASS] Halt instruction"
        );

        System.out.println(
                "Register A: " +
                        VirtualProcessor.hexadecimal(
                                cpu.getRegister(A)
                        )
        );

        System.out.println(
                "=== ALL TESTS PASSED ==="
        );
    }
}
