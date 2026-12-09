package mockClasses;

import achievements.Achievement;
import achievements.AchievementCatalogue;
import achievements.AchievementLevel;
import achievements.AchievementType;

import java.util.UUID;

/**
 * Represents the achievement model mock.
 */
public final class AchievementModelMock {

    /**
     * Entry point for <code>AchievementModelMock</code>.
     *
     * @param args command-line arguments
     * @throws Exception if the operation reports this exception
     */
    public static void main(String[] args) throws Exception {

        System.out.println(
                "=== ACHIEVEMENT MODEL TEST ==="
        );

        AchievementCatalogue catalogue =
                new AchievementCatalogue();

        UUID playerId = UUID.randomUUID();

        var definition = catalogue.require(
                AchievementType.WIN_GAMES
        );

        // TEST 1: LOCKED ACHIEVEMENT

        Achievement locked = new Achievement(
                playerId,
                definition,
                0,
                AchievementLevel.LOCKED,
                null,
                null
        );

        check(!locked.isUnlocked(), "Initially locked");
        check(locked.isVisible(), "Public achievement visible");
        check(locked.getRemainingProgress() == 1,
                "Initial requirement");

        // TEST 2: GOLD ACHIEVEMENT

        Achievement gold = new Achievement(
                playerId,
                definition,
                35,
                AchievementLevel.GOLD,
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );

        check(gold.isUnlocked(), "Gold unlocked");

        check(gold.getUnlockedMilestones() == 2,
                "Two milestones unlocked");

        check(gold.getNextLevel().orElseThrow()
                        == AchievementLevel.DIAMOND,
                "Next level is Diamond");

        check(gold.getRemainingProgress() == 15,
                "Remaining progress");

        check(gold.getProgressPercentage() == 70.0,
                "Absolute progression");

        check(gold.getTierProgressPercentage() == 62.5,
                "Relative tier progression");

        check(gold.getMasteryPercentage() == 50.0,
                "Achievement mastery");

        // TEST 3: COMPLETED ACHIEVEMENT

        Achievement completed = new Achievement(
                playerId,
                definition,
                120,
                AchievementLevel.CHAMP,
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );

        check(completed.isCompleted(),
                "Champ achievement completed");

        check(completed.getRemainingProgress() == 0,
                "No remaining progress");

        check(completed.getNextTier().isEmpty(),
                "No additional tiers");

        check(completed.getMasteryPercentage() == 100.0,
                "Full mastery");

        // TEST 4: HIDDEN ACHIEVEMENT

        Achievement secret = new Achievement(
                playerId,
                catalogue.require(
                        AchievementCatalogue.LUCK_OF_THE_GODS
                ),
                0,
                AchievementLevel.LOCKED,
                null,
                null
        );

        check(!secret.isVisible(),
                "Locked secret achievement hidden");

        check(secret.isSingleLevel(),
                "Single-level achievement");

        check(secret.getNextLevel().orElseThrow()
                        == AchievementLevel.CHAMP,
                "Secret skips intermediate ranks");

        check(secret.getRemainingProgress() == 5,
                "Secret requirement");

        // TEST 5: UNLOCKED SECRET ACHIEVEMENT

        Achievement unlockedSecret = new Achievement(
                playerId,
                secret.getDefinition(),
                5,
                AchievementLevel.CHAMP,
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );

        check(unlockedSecret.isVisible(),
                "Unlocked secret becomes visible");

        check(unlockedSecret.getUnlockedMilestones() == 1,
                "Secret has one unlocked milestone");

        check(unlockedSecret.isCompleted(),
                "Secret achievement completed");

        System.out.println(
                "\nALL ACHIEVEMENT MODEL TESTS PASSED"
        );
    }

    /**
     * Checks the value or state handled by this method.
     *
     * @param condition condition (<code>boolean</code>)
     * @param message message (<code>String</code>)
     */
    private static void check(
            boolean condition,
            String message
    ) {

        if (!condition) {
            throw new AssertionError("[FAIL] " + message);
        }

        System.out.println("[PASS] " + message);
    }
}