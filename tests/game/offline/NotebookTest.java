package game.offline;

import game.ai.core.BotDifficulty;
import game.ai.integration.DeustoBotAdapter;
import game.ai.model.*;
import game.core.GameSetup;
import game.offline.LocalMatchEngine.*;
import ui.match.inGameScreen.GameActionsPanel;

import javax.swing.SwingUtilities;
import java.nio.file.*;
import java.util.*;

public final class NotebookTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        var seats = List.of(new Participant("Human", "Luka", null),
                new Participant("AI", "David", BotDifficulty.DETECTIVE));
        var marks = Set.of(DeustoBotAdapter.card(GameSetup.createActors().getFirst()),
                DeustoBotAdapter.card(GameSetup.createWeapons().getFirst()),
                DeustoBotAdapter.card(GameSetup.createRoomCards().getFirst()));
        var presentation = new SavedPresentation(47, "Private notes", marks, "Luka");
        Path path = Files.createTempFile("offline-notebook", ".save");
        try (var game = new LocalMatchEngine(seats, 1)) {
            boolean single = false;
            for (int i = 0; i < 40 && !single; i++) {
                var view = game.view();
                var result = view.humanTurn()
                        ? game.submitHuman(view.revision(), view.humanActions().orElseThrow().canRoll()
                            ? BotAction.roll() : BotAction.end())
                        : game.stepBot(view.revision());
                check(result.accepted(), result.message());
                var now = result.view();
                if (now.refutationChoice().isPresent()) {
                    var choice = now.refutationChoice().orElseThrow();
                    check(choice.eligibleCards().size() > 1, "One card incorrectly requested a choice");
                    game.resolveRefutationAutomatically(choice.revision());
                    continue;
                }
                var e = now.lastEvent();
                single = e.type() == EventType.SUGGESTED && Objects.equals(e.refuterId(), view.humanId())
                        && e.theory().cards().stream().filter(view.ownCards()::contains).count() == 1;
            }
            check(single, "Expected the seeded automatic refutation");
            game.save(path, presentation);
            try (var loaded = LocalMatchEngine.load(path)) {
                var restored = loaded.restoredPresentation();
                check(presentation.equals(restored), "Lost notes, name, timer or marks");
                check(game.view().history().equals(loaded.view().history()), "Replay changed evidence");
                SwingUtilities.invokeAndWait(() -> {
                    var actions = new GameActionsPanel();
                    var notebook = actions.notebook();
                    notebook.restoreMarks(restored.marks());
                    notebook.setPlayerName(restored.investigator());
                    check(actions.notebook().markedCards().equals(marks), "Notebook lost marks");
                    check(actions.notebook().getPlayerName().equals("Luka"), "Lost investigator");
                    notebook.restoreMarks(Set.of());
                    check(notebook.markedCards().isEmpty(), "Notebook did not clear");
                });
            }
            byte[] saved = Files.readAllBytes(path);
            Files.write(path, Arrays.copyOf(saved, saved.length - 1));
            try (var unexpected = LocalMatchEngine.load(path)) {
                throw new AssertionError("Accepted truncated notebook");
            } catch (java.io.IOException expected) { }
        } finally {
            Files.deleteIfExists(path);
        }
        System.out.println("PASS one-card reply, notebook UI, save, replay and truncated-file handling");
    }
}
