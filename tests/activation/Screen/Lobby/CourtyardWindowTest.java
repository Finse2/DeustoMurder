package activation.Screen.Lobby;

import ui.lobby.LobbyRoster;
import Networking.packets.LobbyStatePacket;
import activation.Screen.connectionValues;
import mockClasses.LobbyDemo;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/** Drives the visible, production host and guest windows. Database settings and clipboard are untouched. */
public final class CourtyardWindowTest {
    public static void main(String[] args) throws Exception {
        connectionValues.setConnectionValues("127.0.0.1", 5050, "Courtyard rehearsal");
        LobbyRoster roster = new LobbyRoster();
        AtomicInteger starts = new AtomicInteger();
        List<LobbyStatePacket.Member> members = LobbyDemo.fullRoster().stream().map(p -> new LobbyStatePacket.Member(
                p.playerID(), p.name(), p.computerName(), p.profileId(), p.slot(), p.character(), p.host(), null)).toList();
        roster.apply(new LobbyStatePacket(1, members.subList(0, 1)), 1);
        LobbyScreen host = edt(() -> new LobbyScreen(roster, true, () -> {
            starts.incrementAndGet();
            roster.markMatchStarted();
        }));
        try {
            LobbyScene scene = edt(() -> find(host, LobbyScene.class, s -> true));
            JButton start = edt(() -> find(host, JButton.class, b -> "Start match".equals(b.getText())));
            check(!edt(start::isEnabled), "Solitary host was allowed to start");
            edt(() -> {
                scene.setAutomatic(false);
                roster.apply(new LobbyStatePacket(2, members), 1);
                return null;
            });
            if (args.length == 1) {
                long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(2);
                while (!edt(scene::assetsReady)) {
                    if (System.nanoTime() > deadline) throw new AssertionError("Timed out decoding character assets");
                    Thread.sleep(30);
                }
                BufferedImage capture = edt(() -> {
                    scene.advance(30);
                    Container content = host.getContentPane();
                    BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D graphics = image.createGraphics();
                    content.printAll(graphics);
                    graphics.dispose();
                    return image;
                });
                ImageIO.write(capture, "png", Path.of(args[0]).toFile());
                // Rejoin one player so the start action still exercises an active entrance.
                roster.apply(new LobbyStatePacket(3, members.subList(0, members.size() - 1)), 1);
                edt(() -> { scene.advance(30); return null; });
                roster.apply(new LobbyStatePacket(4, members), 1);
            }
            edt(() -> {
                check(start.isEnabled(), "Second participant did not enable host start");
                check(scene.actors().stream().anyMatch(a -> a.state().equals("ENTERING")), "Expected active arrival");
                start.doClick(0);
                return null;
            });
            edt(() -> {
                check(starts.get() == 1 && !start.isEnabled(), "Host callback or start acknowledgement failed");
                find(host, JLabel.class, label -> "Match in progress".equals(label.getText()));
                find(host, JButton.class, b -> "Leave".equals(b.getText())).doClick(0);
                check(!host.isDisplayable(), "Leave did not dispose the window");
                return null;
            });
        } finally {
            edt(() -> { host.dispose(); return null; });
        }
        LobbyRoster guestRoster = new LobbyRoster();
        guestRoster.apply(new LobbyStatePacket(2, members), 4);
        LobbyScreen guest = edt(() -> new LobbyScreen(guestRoster));
        try {
            edt(() -> {
                LobbyScene guestScene = find(guest, LobbyScene.class, s -> true);
                check(guestScene.actors().stream().filter(a -> a.state().equals("IDLE")).count() == 3,
                        "Late guest replayed previously connected players");
                check(search(guest, JButton.class, b -> "Start match".equals(b.getText())) == null,
                        "Guest was offered host-only start");
                return null;
            });
        } finally {
            edt(() -> { guest.dispose(); return null; });
        }
        System.out.println("Production host and guest Swing window checks passed.");
    }

    private static <T extends Component> T find(Container container, Class<T> type, Predicate<T> accept) {
        T result = search(container, type, accept);
        if (result == null) throw new AssertionError("Missing " + type.getSimpleName() + " in production window");
        return result;
    }

    private static <T extends Component> T search(Container container, Class<T> type, Predicate<T> accept) {
        for (Component child : container.getComponents()) {
            if (type.isInstance(child) && accept.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container nested) {
                T match = search(nested, type, accept);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static <T> T edt(Callable<T> operation) throws Exception {
        FutureTask<T> task = new FutureTask<>(operation);
        SwingUtilities.invokeLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
