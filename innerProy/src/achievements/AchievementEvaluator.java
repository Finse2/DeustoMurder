package achievements;

import java.util.*;

import static achievements.AchievementType.*;
import static achievements.AchievementCatalogue.*;
import static achievements.MatchAchievementTracker.*;

/**
 * Represents the achievement evaluator.
 */
public final class AchievementEvaluator {

    // PERSISTENT CAREER MATCH MODEL

    /**
     * Represents the data record for career match.
     * @param matchId match ID (<code>UUID</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @param winnerId winner ID (<code>UUID</code>)
     * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
     * @param firstTurnBlindVictory first turn blind victory (<code>boolean</code>)
     */
    public record CareerMatch(

            UUID matchId,
            UUID playerId,
            UUID winnerId,
            Set<UUID> opponents,
            boolean firstTurnBlindVictory

    ) {

        /**
         * Creates a new <code>CareerMatch</code>.
         *
         * @param matchId match ID (<code>UUID</code>)
         * @param playerId player ID (<code>UUID</code>)
         * @param winnerId winner ID (<code>UUID</code>)
         * @param opponents opponents (<code>Set&lt;UUID&gt;</code>)
         * @param firstTurnBlindVictory first turn blind victory (<code>boolean</code>)
         */
        public CareerMatch {

            Objects.requireNonNull(matchId);
            Objects.requireNonNull(playerId);

            opponents = Set.copyOf(opponents);

            if (opponents.contains(playerId)) {
                throw new IllegalArgumentException("Player cannot be their own opponent.");
            }
            if (winnerId != null
                    && !winnerId.equals(playerId)
                    && !opponents.contains(winnerId)) {

                throw new IllegalArgumentException("Winner did not participate.");
            }

            if (firstTurnBlindVictory && !Objects.equals(playerId, winnerId)) {
                throw new IllegalArgumentException(
                        "Blind victory requires a win."
                );
            }
        }

        /**
         * Returns the result of <code>Objects.equals</code>.
         *
         * @return the result of the check
         */
        public boolean won() {
            return Objects.equals(playerId, winnerId);
        }

        /**
         * Returns the result of the from operation.
         *
         * @param match match (<code>MatchSnapshot</code>)
         * @param playerId player ID (<code>UUID</code>)
         * @return the resulting <code>CareerMatch</code> value
         */
        public static CareerMatch from(
                MatchSnapshot match,
                UUID playerId
        ) {
            return new CareerMatch(
                    match.matchId(),
                    playerId,
                    match.winnerId(),
                    match.getOpponents(playerId),
                    match.isFirstTurnBlindVictory(playerId)
            );
        }
    }

    // EVALUATE COMPLETED MATCH
    // Returns INCREMENTAL progress.


    /**
     * Returns the result of the evaluate match operation.
     *
     * @param match match (<code>MatchSnapshot</code>)
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>Map&lt;String, Long&gt;</code> value
     */
    public Map<String, Long> evaluateMatch(
            MatchSnapshot match,
            UUID playerId
    ) {
        Objects.requireNonNull(match);
        Objects.requireNonNull(playerId);

        PlayerSnapshot player = match.requirePlayer(playerId);

        Map<String, Long> progress = new LinkedHashMap<>();

        boolean won = match.isWinner(playerId);

        // DETECTIVE ACHIEVEMENTS

        award(progress, WIN_GAMES, won);

        award(
                progress,
                FIRST_ROUND_WIN,
                match.isFirstTurnBlindVictory(playerId)
        );

        award(
                progress,
                WIN_WITHIN_5_TURNS,
                won
                        && player.winningAccusationTurn() > 0
                        && player.winningAccusationTurn() <= 5
        );

        award(
                progress,
                WIN_WITH_NO_MORE_THAN_3_SUGGESTIONS,
                won && player.suggestionsMade() <= 3
        );

        award(
                progress,
                WIN_GAMES_LASTING_MORE_THAN_30_ROUNDS,

                won && match.totalRounds() >= 30
        );


        // EXPLORATION ACHIEVEMENTS

        award(
                progress,
                TOTAL_TILES_MOVES,
                player.tilesMoved()
        );
        award(
                progress,
                VISIT_EVERY_ROOM_IN_A_MATCH,
                match.visitedEveryRoom(playerId)
        );
        award(
                progress,
                ENTER_THE_SAME_ROOM_5_TIMES_IN_ONE_MATCH,
                player.maximumRoomVisits() >= 5
        );
        award(
                progress,
                ROLL_DOUBLE_SIXES,
                player.doubleSixes()
        );
        award(
                progress,
                ROLL_DOUBLE_ONES,
                player.doubleOnes()
        );
        award(
                progress,
                ROLL_DOUBLE_ONES_3_TIMES_IN_ONE_MATCH,
                player.hasTripleSnakeEyes()
        );

        // MULTIPLAYER ACHIEVEMENTS

        award(
                progress,
                HOST_COMPLETED_GAMES,
                match.isHost(playerId)
        );

        award(
                progress,
                PLAY_MATCHES_WITH_A_FULL_LOBBY,
                match.isFullLobby()
        );

        award(
                progress,
                REVEAL_CARDS_TO_OPPONENTS,
                player.cardsRevealed()
        );

        award(
                progress,
                WIN_WITHOUT_REVEALING_ANY_CARDS,

                won && player.cardsRevealed() == 0
        );


        // FUNNY AND UNLUCKY


        award(
                progress,
                MAKE_INCORRECT_FINAL_ACCUSATIONS,
                player.incorrectAccusations()
        );

        award(
                progress,
                MAKE_AN_ACCUSATION_WITH_EXACTLY_2_CORRECT_CARDS,
                player.twoCorrectAccusations()
        );

        award(
                progress,
                MAKE_AN_ACCUSATION_WITH_ALL_3_CARDS_WRONG,
                player.allWrongAccusations()
        );

        award(
                progress,
                INCORRECTLY_ACCUSE_IN_YOUR_FIRST_TURN,
                player.firstTurnWrongAccusation()
        );


        // CAREER ACHIEVEMENTS


        award(progress, TOTAL_COMPLETED_MATCHES, 1);

        award(
                progress,
                TOTAL_SUGGESTIONS_MADE,
                player.suggestionsMade()
        );

        award(
                progress,
                TOTAL_FINAL_ACCUSATIONS,
                player.totalAccusations()
        );


        // SECRET DETECTIVE ACHIEVEMENTS


        award(
                progress,
                MIND_READER,
                player.firstSuggestionCorrect()
        );

        award(
                progress,
                THE_BROKEN_RECORD,
                player.hasRepeatedSuggestion()
        );

        award(
                progress,
                ONE_ROOM_WONDER,

                won && player.distinctRoomsVisited() == 1
        );

        award(
                progress,
                THE_IMPOSTOR,

                won && player.ultimateBetrayal()
        );


        // SECRET FUNNY ACHIEVEMENTS

        award(
                progress,
                SELF_INCRIMINATION,
                player.selfIncriminations()
        );

        award(
                progress,
                THE_WORST_SUGGESTION,
                player.worstSuggestions()
        );

        award(
                progress,
                THE_PARROT,
                player.copiedSuggestions()
        );

        award(
                progress,
                EVERYONE_SUSPECTS_ME,
                player.suspectedBy().size() >= 3
        );

        // SECRET LUCK ACHIEVEMENTS


        award(
                progress,
                THE_NUMBER_SEVEN,
                player.sevenStreaks()
        );

        award(
                progress,
                PERFECTLY_BALANCED,
                player.hasBalancedStartingHand()
        );

        award(
                progress,
                AGAINST_ALL_ODDS,

                won && player.hasNoStartingSuspects()
        );

        award(
                progress,
                THE_UNSOLVED_CASE,
                match.everyoneAccusedIncorrectly()
        );


        // ULTRA SECRET ACHIEVEMENTS

        award(
                progress,
                ITS_BEEN_84_YEARS,
                match.totalRounds() > 100
        );

        award(
                progress,
                THE_ULTIMATE_BETRAYAL,

                won && player.ultimateBetrayal()
        );

        award(
                progress,
                PROBABILITY_HAS_LEFT_THE_CHAT,
                player.tripleDoubleSixes()
        );

        return Collections.unmodifiableMap(progress);
    }


    // EVALUATE ALL MATCH PARTICIPANTS


    /**
     * Returns the result of the evaluate match operation.
     *
     * @param match match (<code>MatchSnapshot</code>)
     * @return the resulting <code>Map&lt;UUID, Map&lt;String, Long&gt;&gt;</code> value
     */
    public Map<UUID, Map<String, Long>> evaluateMatch(
            MatchSnapshot match
    ) {
        Objects.requireNonNull(match);

        Map<UUID, Map<String, Long>> result =
                new LinkedHashMap<>();

        for (UUID playerId : match.players().keySet()) {

            result.put(
                    playerId,
                    evaluateMatch(match, playerId)
            );
        }

        return Collections.unmodifiableMap(result);
    }


    // EVALUATE CAREER HISTORY
    // Returns ABSOLUTE progress.
    // History must contain completed matches,
    // ordered from oldest to newest.


    /**
     * Returns the result of the evaluate career operation.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param history history (<code>List&lt;CareerMatch&gt;</code>)
     * @return the resulting <code>Map&lt;String, Long&gt;</code> value
     */
    public Map<String, Long> evaluateCareer(
            UUID playerId,
            List<CareerMatch> history

    ) {
        Objects.requireNonNull(playerId);

        history = List.copyOf(history);

        Set<UUID> processedMatches =
                new HashSet<>();

        Set<UUID> distinctOpponents =
                new HashSet<>();

        Map<UUID, Long> victoriesAgainst =
                new HashMap<>();

        long winStreak = 0;
        long bestWinStreak = 0;

        long lossStreak = 0;
        long bestLossStreak = 0;

        long blindWinStreak = 0;
        long bestBlindWinStreak = 0;

        long revengeVictories = 0;

        UUID previousWinner = null;

        for (CareerMatch match : history) {
            if (!match.playerId().equals(playerId)) {
                throw new IllegalArgumentException("Career history contains another player.");
            }

            if (!processedMatches.add(match.matchId())) {
                throw new IllegalArgumentException("Duplicate match in career history.");
            }

            distinctOpponents.addAll(
                    match.opponents()
            );

            if (match.won()) {
                // WINNING STREAK

                winStreak++;

                lossStreak = 0;

                bestWinStreak = Math.max(
                        bestWinStreak,
                        winStreak
                );

                // RECURRING RIVALS

                for (UUID opponent : match.opponents()) {
                    victoriesAgainst.merge(
                            opponent,
                            1L,
                            Long::sum
                    );
                }

                // REVENGE VICTORY

                if (previousWinner != null
                        && !previousWinner.equals(playerId)
                        && match.opponents()
                        .contains(previousWinner)) {

                    revengeVictories++;
                }

            } else {

                // LOSING STREAK

                lossStreak++;

                winStreak = 0;

                bestLossStreak = Math.max(
                        bestLossStreak,
                        lossStreak
                );
            }

            // LUCK OF THE GODS

            if (match.firstTurnBlindVictory()) {
                blindWinStreak++;

                bestBlindWinStreak = Math.max(
                        bestBlindWinStreak,
                        blindWinStreak
                );

            } else {
                blindWinStreak = 0;
            }
            previousWinner = match.winnerId();
        }
        long mostVictoriesAgainstOpponent =
                victoriesAgainst.values()
                        .stream()
                        .mapToLong(Long::longValue)
                        .max()
                        .orElse(0);

        Map<String, Long> progress = new LinkedHashMap<>();

        progress.put(
                CONSECUTIVE_WINS.getCode(),
                bestWinStreak
        );

        progress.put(
                CONSECUTIVE_LOSSES.getCode(),
                bestLossStreak
        );

        progress.put(
                DEFEAT_THE_SAME_OPPONENT.getCode(),
                mostVictoriesAgainstOpponent
        );

        progress.put(
                DEFEAT_THE_PREVIOUS_MATCH_WINNER.getCode(),
                revengeVictories
        );

        progress.put(
                DISTINCT_OPPONENTS_PLAYED_AGAINST.getCode(),
                (long) distinctOpponents.size()
        );

        progress.put(
                LUCK_OF_THE_GODS,
                bestBlindWinStreak
        );

        return Collections.unmodifiableMap(progress);
    }


    // ACHIEVEMENT COLLECTOR
    // Returns ABSOLUTE milestone progress.

    /**
     * Returns the result of the evaluate collector operation.
     *
     * @param catalogue catalogue (<code>AchievementCatalogue</code>)
     * @param unlockedLevels unlocked levels (<code>Map&lt;String, AchievementLevel&gt;</code>)
     * @return the resulting <code>long</code> value
     */
    public long evaluateCollector(
            AchievementCatalogue catalogue,

            Map<String, AchievementLevel> unlockedLevels

    ) {

        Objects.requireNonNull(catalogue);
        Objects.requireNonNull(unlockedLevels);

        long milestones = 0;

        String collectorCode =
                TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED
                        .getCode();

        for (AchievementCatalogue.Entry entry :
                catalogue.getAll()) {

            // Exclude the collector's own milestones
            // to avoid recursive progression.

            if (entry.code().equals(collectorCode)) {
                continue;
            }

            AchievementLevel unlockedLevel =
                    unlockedLevels.getOrDefault(
                            entry.code(),
                            AchievementLevel.LOCKED
                    );

            for (AchievementCatalogue.Tier tier :
                    entry.tiers()) {

                if (unlockedLevel.isAtLeast(tier.level())) {

                    milestones++;
                }
            }
        }

        return milestones;
    }

    // PROGRESS HELPERS


    /**
     * Performs the award operation.
     * Delegates to <code>award</code>.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @param type type (<code>AchievementType</code>)
     * @param condition condition (<code>boolean</code>)
     */
    private void award(

            Map<String, Long> progress,
            AchievementType type,
            boolean condition

    ) {

        award(
                progress,
                type.getCode(),
                condition ? 1L : 0L
        );
    }

    /**
     * Performs the award operation.
     * Delegates to <code>award</code>.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @param type type (<code>AchievementType</code>)
     * @param amount amount (<code>long</code>)
     */
    private void award(

            Map<String, Long> progress,
            AchievementType type,
            long amount

    ) {
        award(
                progress,
                type.getCode(),
                amount
        );
    }

    /**
     * Performs the award operation.
     * Delegates to <code>award</code>.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @param code code (<code>String</code>)
     * @param condition condition (<code>boolean</code>)
     */
    private void award(

            Map<String, Long> progress,
            String code,
            boolean condition
    ) {
        award(
                progress,
                code,
                condition ? 1L : 0L
        );
    }

    /**
     * Performs the award operation.
     *
     * @param progress progress (<code>Map&lt;String, Long&gt;</code>)
     * @param code code (<code>String</code>)
     * @param amount amount (<code>long</code>)
     */
    private void award(

            Map<String, Long> progress,
            String code,
            long amount

    ) {

        if (amount < 0) {
            throw new IllegalArgumentException(
                    "Achievement progress cannot be negative.");
        }

        if (amount > 0) {

            progress.merge(
                    code,
                    amount,
                    Math::addExact
            );
        }
    }
}