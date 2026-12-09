// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import static java.nio.file.StandardCopyOption.*;

/**
 * Explicit, local export. Descriptions can contain the local investigator's
 * private evidence; callers must make that clear before writing a file.
 */
public final class InvestigationExport {
    private InvestigationExport() {}

    public static void timeline(Path path, List<TimelineEvent> events) throws IOException {
        atomic(path, out -> {
            out.write("sequence,timestamp,type,player,description");
            out.newLine();
            for (TimelineEvent event : events) {
                out.write(Integer.toString(event.sequence()));
                out.write(',');
                out.write(csv(event.timestamp().toString()));
                out.write(',');
                out.write(csv(event.type().name()));
                out.write(',');
                out.write(csv(event.displayPlayer()));
                out.write(',');
                out.write(csv(event.description()));
                out.newLine();
            }
        });
    }

    public static void analytics(Path path, MatchAnalytics.Report report) throws IOException {
        atomic(path, out -> {
            out.write("player,events,turn_starts,moves,suggestions,refutations,"
                    + "correct_accusations,incorrect_accusations");
            out.newLine();
            for (MatchAnalytics.PlayerReport player : report.players()) {
                out.write(csv(player.player()));
                out.write("," + player.events() + "," + player.turns()
                        + "," + player.moves() + "," + player.suggestions()
                        + "," + player.refutations() + "," + player.correct()
                        + "," + player.incorrect());
                out.newLine();
            }
        });
    }

    @FunctionalInterface
    private interface Writer { void write(BufferedWriter writer) throws IOException; }

    private static void atomic(Path path, Writer operation) throws IOException {
        Path target = path.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "dm-report-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary,
                    StandardCharsets.UTF_8)) {
                operation.write(writer);
            }
            try {
                Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Protect spreadsheet readers against formula injection from player aliases. */
    static String csv(String input) {
        String text = input == null ? "" : input;
        String leading = text.stripLeading();
        if (!leading.isEmpty() && "=+-@".indexOf(leading.charAt(0)) >= 0
                || text.startsWith("\t") || text.startsWith("\r") || text.startsWith("\n"))
            text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
