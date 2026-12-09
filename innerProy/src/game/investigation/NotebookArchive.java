// En esta clase ha colaborado ChatGPT.
package game.investigation;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.nio.file.StandardCopyOption.*;

/**
 * A small bounded binary format, versioned and independent of Java serialization.
 * The file contains private user annotations; it is never uploaded or shared.
 */
public final class NotebookArchive {
    private static final int MAGIC = 0x444D4E42;
    private static final int VERSION = 1;
    private static final int MAX_BYTES = 4_000_000;
    private NotebookArchive() {}

    public static void save(Path path, CaseNotebook.Snapshot snapshot) throws IOException {
        Objects.requireNonNull(snapshot);
        Path target = path.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "dm-notebook-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                List<EvidenceKey> cards = new ArrayList<>(snapshot.marks().keySet());
                Collections.sort(cards);
                out.writeInt(cards.size());
                for (EvidenceKey card : cards) {
                    writeKey(out, card);
                    out.writeUTF(snapshot.marks().get(card).name());
                }
                List<CaseTheory> theories = new ArrayList<>(snapshot.refuted());
                theories.sort(Comparator.comparing(CaseTheory::label));
                out.writeInt(theories.size());
                for (CaseTheory theory : theories)
                    for (EvidenceKey key : theory.cards()) writeKey(out, key);
                out.writeUTF(snapshot.notes());
            }
            if (Files.size(temporary) > MAX_BYTES)
                throw new IOException("Notebook archive exceeds size limit");
            try {
                Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static CaseNotebook.Snapshot load(Path path) throws IOException {
        if (Files.size(path) > MAX_BYTES) throw new IOException("Notebook is too large");
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(path)))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION)
                throw new IOException("Unsupported notebook format");
            Map<EvidenceKey, CaseNotebook.Mark> marks = new LinkedHashMap<>();
            int markCount = count(in, 150);
            for (int i = 0; i < markCount; i++) {
                EvidenceKey key = readKey(in);
                CaseNotebook.Mark mark = CaseNotebook.Mark.valueOf(in.readUTF());
                if (marks.putIfAbsent(key, mark) != null)
                    throw new IOException("Repeated card");
            }
            Set<CaseTheory> theories = new LinkedHashSet<>();
            int theoryCount = count(in, 20_000);
            for (int i = 0; i < theoryCount; i++) {
                CaseTheory theory = new CaseTheory(readKey(in), readKey(in), readKey(in));
                if (!theories.add(theory)) throw new IOException("Repeated theory");
            }
            String notes = in.readUTF();
            if (in.read() != -1) throw new IOException("Unexpected trailing data");
            return new CaseNotebook.Snapshot(marks, theories, notes);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid notebook content", ex);
        }
    }

    private static int count(DataInputStream in, int max) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > max) throw new IOException("Invalid entry count");
        return count;
    }

    private static void writeKey(DataOutputStream out, EvidenceKey key) throws IOException {
        out.writeUTF(key.kind().name());
        out.writeUTF(key.name());
    }

    private static EvidenceKey readKey(DataInputStream in) throws IOException {
        return new EvidenceKey(EvidenceKey.Kind.valueOf(in.readUTF()), in.readUTF());
    }
}
