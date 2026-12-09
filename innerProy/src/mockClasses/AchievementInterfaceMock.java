package mockClasses;

import achievements.*;
import ui.achievements.*;
import utils.JDBC.DatabaseService;
import utils.JDBC.DAO.PlayerDAO;

import javax.swing.*;
import java.util.*;

/** Integration test of the actual catalogue, JDBC data and Swing presentation models. */
public final class AchievementInterfaceMock {
    /**
     * Entry point for <code>AchievementInterfaceMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {
        System.out.println("=== ACHIEVEMENT INTERFACE TEST ===");
        DatabaseService database = DatabaseService.getInstance();
        try {
            database.initialize();
            AchievementManager manager = new AchievementManager(database);
            manager.initializeAchievements();
            UUID player = UUID.randomUUID();
            new PlayerDAO(database).createPlayer(player, "Archive interface test");
            AchievementCatalogue catalogue = manager.getCatalogue();
            var initial = AchievementViewModel.load(manager, player);
            check(initial.entries().size() == catalogue.getFamilyCount(), "All catalogue families loaded");
            check(initial.totalMilestones() == catalogue.getMilestoneCount(), "Milestone denominator from catalogue");
            check(initial.collectibleTotal() == catalogue.getCollectibleMilestoneCount(), "Collector denominator excludes its own tiers");
            check(initial.unlockedMilestones() == 0 && initial.completionFraction() == 0, "New profile starts at zero");
            check(initial.entries().stream().filter(AchievementViewModel::masked).count()
                    == catalogue.getHiddenAchievements().size(), "All locked secret achievements masked");
            for (var entry : initial.entries()) {
                if (entry.masked()) {
                    checkSecret(entry);
                }
            }
            System.out.println("[PASS] Masked secrets expose no names, criteria, icons or progression");
            var secretDefinition = catalogue.getHiddenAchievements().getFirst();
            var search = AchievementFilter.apply(initial.entries(), secretDefinition.name(),
                    AchievementFilter.ALL_CATEGORIES, AchievementFilter.Status.ALL, AchievementFilter.Sort.NAME);
            check(search.stream().noneMatch(AchievementViewModel::masked), "Secret name does not reveal a masked entry");
            check(AchievementFilter.apply(initial.entries(), "", AchievementFilter.ALL_CATEGORIES,
                    AchievementFilter.Status.SECRET, AchievementFilter.Sort.CATALOGUE).size()
                    == catalogue.getHiddenAchievements().size(), "Secret filter includes classified placeholders");
            check(AchievementFilter.apply(initial.entries(), "", AchievementFilter.ALL_CATEGORIES,
                    AchievementFilter.Status.UNLOCKED, AchievementFilter.Sort.CATALOGUE).isEmpty(), "Unlocked filter on fresh profile");

            var wins = catalogue.require(AchievementType.WIN_GAMES);
            long bronze = wins.getRequirement(AchievementLevel.BRONZE);
            manager.updateAchievement(player, wins.code(), bronze);
            var revealed = AchievementViewModel.load(manager, player);
            var winCard = revealed.entries().stream().filter(e -> e.name().equals(wins.name())).findFirst().orElseThrow();
            check(winCard.level() == AchievementLevel.BRONZE && winCard.progress() == bronze, "Real JDBC Bronze tier displayed");
            check(winCard.nextTier().orElseThrow().level() == AchievementLevel.GOLD, "Next tier comes from catalogue");
            check(winCard.nextTier().orElseThrow().requirement() == wins.getRequirement(AchievementLevel.GOLD), "Correct next tier requirement");
            check(revealed.unlockedMilestones() == 1, "Milestone counter updated");
            check(revealed.collectibleUnlocked() == 1, "Collector progress counts unlocked milestone");
            check(AchievementFilter.apply(revealed.entries(), wins.name(), wins.category(),
                    AchievementFilter.Status.UNLOCKED, AchievementFilter.Sort.NAME).contains(winCard), "Search, category and unlocked filters compose");

            var firstSecretTier = secretDefinition.tiers().getFirst();
            manager.updateAchievement(player, secretDefinition.code(), firstSecretTier.requirement());
            var afterSecret = AchievementViewModel.load(manager, player);
            var secretCard = afterSecret.entries().stream().filter(e -> !e.masked() && e.name().equals(secretDefinition.name())).findFirst().orElseThrow();
            check(secretCard.secret() && secretCard.level() == firstSecretTier.level(), "Discovered secret reveals its real identity");
            check(afterSecret.entries().stream().filter(AchievementViewModel::masked).count()
                    == catalogue.getHiddenAchievements().size() - 1, "Only discovered secret is unmasked");
            manager.updateAchievement(player, wins.code(), wins.tiers().getLast().requirement());
            var mastered = AchievementViewModel.load(manager, player);
            var finalCard = mastered.entries().stream().filter(e -> e.name().equals(wins.name())).findFirst().orElseThrow();
            check(finalCard.completed() && finalCard.nextTier().isEmpty() && finalCard.progressFraction() == 1.0, "Mastered card has no nonexistent next tier");
            check(AchievementFilter.apply(mastered.entries(), "", AchievementFilter.ALL_CATEGORIES,
                    AchievementFilter.Status.COMPLETED, AchievementFilter.Sort.TIER).contains(finalCard), "Completed filter");
            check(AchievementFilter.apply(mastered.entries(), "a query that cannot exist 9387", AchievementFilter.ALL_CATEGORIES,
                    AchievementFilter.Status.ALL, AchievementFilter.Sort.CATALOGUE).isEmpty(), "Empty search results");
            SwingUtilities.invokeAndWait(() -> {
                AchievementsPanel panel = new AchievementsPanel();
                panel.setSnapshot(mastered);
                check(new AchievementCard(finalCard).getPreferredSize().height > 0, "Swing achievement card constructed on EDT");
                check(panel.getComponentCount() > 0, "Swing archive constructed on EDT");
            });
            System.out.println("ALL ACHIEVEMENT INTERFACE TESTS PASSED");
        } finally { database.shutdown(); }
    }
    /**
     * Checks the secret.
     *
     * @param entry entry (<code>AchievementViewModel</code>)
     */
    private static void checkSecret(AchievementViewModel entry) {
        if (!entry.name().equals("Classified achievement") || !entry.category().equals("Classified")
                || entry.progress() != 0 || !entry.tiers().isEmpty() || entry.icon() != null || entry.border() != null
                || !entry.searchableText().equals("classified achievement")) {
            throw new AssertionError("[FAIL] Secret information leaked into presentation model");
        }
    }
    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param name name (<code>String</code>)
     */
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError("[FAIL] " + name);
        System.out.println("[PASS] " + name);
    }
}
