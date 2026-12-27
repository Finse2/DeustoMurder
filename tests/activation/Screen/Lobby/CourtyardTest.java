package activation.Screen.Lobby;

import ui.lobby.LobbyRoster;
import mockClasses.LobbyDemo;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;

/** Deterministic scene lifecycle checks. Run through tools/lobby.py test. */
public final class CourtyardTest {
    public static void main(String[] args) throws Exception {
        Path emptyResources = Files.createTempDirectory("deusto-empty-courtyard");
        try {
            SwingUtilities.invokeAndWait(() -> {
                lifecycle(emptyResources);
                lateArrival(emptyResources);
                timing(emptyResources);
                profileAndResize(emptyResources);
            });
            CourtyardAssetsTest.run(emptyResources);
            System.out.println("Courtyard scene checks passed.");
        } finally {
            Files.delete(emptyResources);
        }
    }

    private static LobbyScene scene(Path resources) {
        LobbyScene scene = new LobbyScene(resources);
        scene.setAutomatic(false);
        scene.setSize(960, 720);
        return scene;
    }

    private static void lifecycle(Path root) {
        LobbyScene scene = scene(root);
        List<String> completions = new ArrayList<>();
        scene.setAnimationCompletionListener((id, phase) -> {
            if (id == 1) completions.add(phase);
        });
        List<LobbyRoster.Entry> members = LobbyDemo.fullRoster();
        scene.setRoster(List.of(), null);
        check(scene.actors().isEmpty(), "Empty lobby has a visual occupant");
        scene.setRoster(members.subList(0, 1), null);
        check(state(scene, 1).equals("ENTERING"), "First join did not enter");
        scene.advance(.10);
        LobbyScene.ActorView moving = actor(scene, 1);
        scene.setRoster(members.subList(0, 1), null);
        check(moving.equals(actor(scene, 1)), "Duplicate join changed animation or position");
        settle(scene);
        LobbyScene.ActorView host = actor(scene, 1);
        check(host.state().equals("IDLE") && host.opacity() > .95, "Host did not settle with visible overlay");
        scene.setRoster(members.subList(0, 2), null);
        scene.advance(.12);
        scene.setRoster(members, null);
        check(scene.actors().size() == 4, "Some simultaneous joins were lost");
        check(state(scene, 1).equals("IDLE") && state(scene, 2).equals("ENTERING"), "An existing actor restarted");
        settle(scene);
        List<LobbyScene.ActorView> all = scene.actors();
        check(new HashSet<>(all.stream().map(LobbyScene.ActorView::slot).toList()).size() == 4, "Slots collide");
        for (int i = 0; i < all.size(); i++) {
            check(all.get(i).state().equals("IDLE"), "A character never reached idle");
            check(all.get(i).slot() == all.get(i).id() - 1, "Local slot selection replaced server assignment");
            check(all.get(i).character() == members.get(all.get(i).slot()).character(),
                    "Visual model disagrees with the server's cast");
            if (i > 0) check(all.get(i - 1).y() <= all.get(i).y(), "Paint order is not back to front");
        }
        near(actor(scene, 1).x(), host.x(), "Host moved when guests joined");
        near(actor(scene, 1).y(), host.y(), "Host depth changed when guests joined");
        scene.setRoster(members.subList(1, 4), null);
        check(state(scene, 1).equals("LEAVING"), "Host disconnect retained connected visual state");
        scene.setRoster(members.subList(3, 4), null);
        check(state(scene, 2).equals("LEAVING") && state(scene, 3).equals("LEAVING"), "Batch departure failed");
        scene.advance(.3);
        check(actor(scene, 1).opacity() < host.opacity(), "Departing host overlay did not fade");
        settle(scene);
        check(scene.actors().size() == 1, "Departed actors were retained");
        check(completions.equals(List.of("ENTERING", "TURNING", "LEAVING")), "Completion callback order or count changed");
        scene.setRoster(List.of(), null);
        scene.setRoster(List.of(), null);
        settle(scene);
        check(scene.actors().isEmpty(), "Duplicate departure retained actors");

        for (int i = 0; i < 15; i++) {
            int leavingId = 10 + i * 2;
            int returningId = leavingId + 1;
            scene.setRoster(List.of(LobbyDemo.entry(2, leavingId)), null);
            scene.advance(.20);
            scene.setRoster(List.of(), null);
            scene.advance(.05);
            scene.setRoster(List.of(LobbyDemo.entry(2, returningId)), null);
            settle(scene);
            check(scene.actors().size() == 1 && state(scene, returningId).equals("IDLE"),
                    "Reconnect retained an earlier session");
            scene.setRoster(List.of(), null);
            settle(scene);
            check(scene.actors().isEmpty(), "Repeated reconnect left a visual occupant");
        }
        scene.close();
    }

    private static void lateArrival(Path root) {
        LobbyScene scene = scene(root);
        List<LobbyRoster.Entry> three = LobbyDemo.fullRoster().subList(0, 3);
        scene.setRoster(three, 3);
        check(state(scene, 1).equals("IDLE") && state(scene, 2).equals("IDLE"), "Snapshot replayed old arrivals");
        check(state(scene, 3).equals("ENTERING"), "Snapshot skipped local entrance");
        LobbyScene.ActorView before = actor(scene, 3);
        scene.advance(.20);
        LobbyScene.ActorView after = actor(scene, 3);
        check(before.x() != after.x() || before.y() != after.y(), "Entrance remained stationary");
        scene.setPaused(true);
        scene.advance(1);
        check(after.equals(actor(scene, 3)), "Pause advanced the scene");
        scene.setPaused(false);
        settle(scene);
        check(state(scene, 3).equals("IDLE"), "Resume did not finish arrival");
        scene.close();
    }

    private static void timing(Path root) {
        LobbyScene fast = scene(root);
        LobbyScene slow = scene(root);
        var snapshot = List.of(LobbyDemo.entry(1, 17));
        fast.setRoster(snapshot, 17);
        slow.setRoster(snapshot, 17);
        for (int i = 0; i < 36; i++) fast.advance(1.0 / 60);
        for (int i = 0; i < 12; i++) slow.advance(1.0 / 20);
        near(actor(fast, 17).x(), actor(slow, 17).x(), "Horizontal speed depends on render FPS");
        near(actor(fast, 17).y(), actor(slow, 17).y(), "Depth speed depends on render FPS");
        fast.close();
        slow.close();
    }

    private static void profileAndResize(Path root) {
        LobbyScene scene = scene(root);
        scene.setEffects(false, false);
        LobbyRoster.Entry member = LobbyDemo.entry(0, 9);
        scene.setRoster(List.of(withPicture(member, Color.MAGENTA)), null);
        settle(scene);
        long magenta = countColor(paint(scene), Color.MAGENTA);
        check(magenta > 5, "Missing first avatar");
        scene.setRoster(List.of(withPicture(member, Color.CYAN)), null);
        check(countColor(paint(scene), Color.CYAN) > 5, "Profile change did not update the overlay");
        LobbyScene.ActorView before = actor(scene, 9);
        for (int[] size : new int[][]{{500, 1000}, {1680, 600}, {640, 480}}) {
            scene.setSize(size[0], size[1]);
            check(countColor(paint(scene), Color.CYAN) > 5, "Avatar left the viewport on resize");
            check(before.equals(actor(scene, 9)), "Resize changed world position");
        }
        scene.close();
    }

    private static LobbyRoster.Entry withPicture(LobbyRoster.Entry member, Color color) {
        BufferedImage picture = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.setColor(color);
        graphics.fillRect(0, 0, 40, 40);
        graphics.dispose();
        return new LobbyRoster.Entry(member.playerID(), member.name(), member.computerName(),
                member.profileId(), member.slot(), member.character(), member.host(), member.initiallyPresent(), picture);
    }

    private static BufferedImage paint(LobbyScene scene) {
        BufferedImage image = new BufferedImage(scene.getWidth(), scene.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        scene.paint(graphics);
        graphics.dispose();
        return image;
    }

    private static long countColor(BufferedImage image, Color color) {
        long count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) == color.getRGB()) count++;
            }
        }
        return count;
    }

    private static void settle(LobbyScene scene) {
        for (int i = 0; i < 400; i++) scene.advance(.05);
    }

    private static LobbyScene.ActorView actor(LobbyScene scene, int id) {
        return scene.actors().stream().filter(view -> view.id() == id).findFirst().orElseThrow();
    }

    private static String state(LobbyScene scene, int id) { return actor(scene, id).state(); }
    private static void near(double left, double right, String message) { check(Math.abs(left - right) < 1e-8, message); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
