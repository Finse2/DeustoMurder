package mockClasses;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import administration.AdminBootstrap;
import app.ApplicationContext;

import activation.Screen.Lobby.LobbyRoster;
import game.core.Game;
import game.core.GameSetup;
import game.core.GameStartResult;
import game.history.GameHistory;
import model.Actor;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.BoardFactory;
import model.board.RawPiece;
import ui.chat.Chat;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.cardDisplayer.PlayersHandsRendererHeader;
import ui.match.inGameScreen.InGameScreen;

public class InGameScreenMock {

    private static final String TEST_USERNAME = "Eris";

    private final LobbyRoster roster = new LobbyRoster();

    public InGameScreenMock(
            BoardLayout board,
            List<Actor> actors
    ) {
        this(board, actors, new GameHistory());
    }

    public InGameScreenMock(
            BoardLayout board,
            List<Actor> actors,
            GameHistory history
    ) {

        PlayersHandsRendererHeader[] headers = {

                new PlayersHandsRendererHeader(
                        Actor.class, null
                ),

                new PlayersHandsRendererHeader(
                        Weapon.class
                ),

                new PlayersHandsRendererHeader(
                        Room.class
                )
        };

        PlayersCardsRenderer hand =
                new PlayersCardsRenderer(
                        headers,
                        CardRendererMock.createHand()
                );

        // Initialize chat using the administrative
        // test username.

        Chat chat = new Chat(
                actors.stream()
                        .map(Actor::getName)
                        .toList(),
                TEST_USERNAME
        );

        InGameScreen screen = new InGameScreen(
                board,
                actors,
                hand,
                chat,
                history,
                roster
        );

        // Preserve the original dice test.

        screen.getActionsPanel().setOnDiceRolled(
                (first, second) ->
                        System.out.println(
                                "DADOS: "
                                        + first
                                        + " + "
                                        + second
                                        + " = "
                                        + (first + second)
                        )
        );

        screen.setVisible(true);

        System.out.println();
        System.out.println("=== IN-GAME SCREEN MOCK ===");
        System.out.println(
                "Local username: " + TEST_USERNAME
        );

        System.out.println(
                "Administrative service: "
                        + ApplicationContext.getInstance()
                        .getAdminService()
                        .map(service -> "ENABLED")
                        .orElse("DISABLED")
        );

        System.out.println(
                "Red Terminal command: "
                        + "/RedTerminalStartCodeEris"
        );

        System.out.println("===========================");
    }

    public static void main(String[] args) throws Exception {

        // Configure the database.

        utils.AppPaths.configureDatabase();

        ApplicationContext context =
                ApplicationContext.getInstance();

        // Initialize the application and optionally
        // provision the local administrative account.

        context.initialize(
                AdminBootstrap.provisionIfRequested()
                        .orElse(null)
        );

        // Ensure proper database and admin shutdown.

        Runtime.getRuntime().addShutdownHook(
                new Thread(
                        context::shutdown,
                        "Mock-Application-Shutdown"
                )
        );

        SwingUtilities.invokeLater(() -> {

            List<Actor> actors =
                    GameSetup.createActors()
                            .subList(0, 4);

            int[][] positions = {

                    {0, 5},
                    {22, 5},
                    {22, 15},
                    {0, 16}
            };

            RawPiece[] pieces = new RawPiece[4];

            Game game = new Game();

            for (int i = 0; i < pieces.length; i++) {

                Player player = new Player(
                        actors.get(i),
                        new ArrayList<>(),
                        i
                );

                game.addPlayer(player);

                pieces[i] = new RawPiece(
                        player.getPiece(),
                        positions[i][0],
                        positions[i][1]
                );
            }

            BoardLayout board = new BoardLayout(
                    BoardLayout.GRID_ROWS,
                    BoardLayout.GRID_COLUMNS,
                    BoardFactory.createRawRooms(),
                    pieces
            );

            game.setBoard(board);

            GameStartResult result = game.startGame();

            if (!result.isSuccessful()) {

                throw new IllegalStateException(
                        result.getMessage()
                );
            }

            // Launch the visual game screen.

            new InGameScreenMock(board, actors);
        });
    }
}