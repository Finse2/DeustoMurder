package game.ai.core;

import game.ai.knowledge.BotKnowledge;
import game.ai.deduction.DeductionEngine.DeductionResult;
import game.ai.deduction.ProbabilityEngine.Report;
import game.ai.knowledge.BotKnowledge.OwnershipSnapshot;
import game.ai.knowledge.BotKnowledge.RefutationObservation;
import game.ai.model.*;
import game.ai.strategy.*;
import java.util.*;

public final class ArtificialDetective {
    private final UUID matchId;
    private final int playerId;
    private final BotDifficulty difficulty;
    private final BotKnowledge knowledge;
    private final BotStrategy strategy;
    private final Random random;
    private final long decisionSeed;
    private final long probabilitySeed;

    public ArtificialDetective(UUID matchId, int playerId, BotDifficulty difficulty,
                               CardCatalogue catalogue, Collection<CardRef> ownCards,
                               Collection<CardRef> publicClues, long seed) {
        this(matchId, playerId, difficulty, catalogue, ownCards, publicClues, seed, null);
    }
    public ArtificialDetective(UUID matchId, int playerId, BotDifficulty difficulty,
                               CardCatalogue catalogue, Collection<CardRef> ownCards,
                               Collection<CardRef> publicClues, long seed, Map<Integer, Integer> handSizes) {
        this.matchId = Objects.requireNonNull(matchId);
        this.playerId = playerId;
        this.difficulty = Objects.requireNonNull(difficulty);
        knowledge = handSizes == null ? new BotKnowledge(catalogue, ownCards, publicClues)
                : new BotKnowledge(catalogue, ownCards, publicClues, playerId, handSizes);
        strategy = switch (difficulty) { case ROOKIE -> new RookieStrategy(); case DETECTIVE, INSPECTOR, MASTERMIND -> new DetectiveStrategy(); };
        random = new Random(seed);
        decisionSeed = seed;
        probabilitySeed = seed ^ 0x9E3779B97F4A7C15L;
    }
    public UUID matchId() { return matchId; }
    public int playerId() { return playerId; }
    public BotDifficulty difficulty() { return difficulty; }
    public BotKnowledge.View knowledge() { return knowledge.view(); }
    public Optional<OwnershipSnapshot> ownership() { return knowledge.ownership(); }
    public synchronized Optional<DeductionResult> deduce() { return knowledge.deduce(); }
    public synchronized Optional<Report> estimate() { return knowledge.estimate(probabilitySeed); }
    public synchronized boolean observeRefutation(RefutationObservation observation) { return knowledge.observeRefutation(observation); }
    public synchronized void observeRevealedCard(CardRef card) { knowledge.observeCard(card); }
    public synchronized void observeAcceptedSuggestion(Theory theory) { knowledge.observeAcceptedSuggestion(theory); }
    public synchronized void observeRoomEntry(String room) { knowledge.observeRoomEntry(room); }
    public synchronized Optional<BotDecision> decide(BotSnapshot snapshot) {
        return decideWith(snapshot, random);
    }
    /** Offline decisions depend on the revision, allowing deterministic journal replay. */
    public synchronized Optional<BotDecision> decideDeterministic(BotSnapshot snapshot) {
        return decideWith(snapshot, new Random(decisionSeed ^ (snapshot.revision() * 0x9E3779B97F4A7C15L)));
    }
    private Optional<BotDecision> decideWith(BotSnapshot snapshot, Random random) {
        if (!matchId.equals(snapshot.matchId()) || playerId != snapshot.playerId()) throw new IllegalArgumentException("Wrong bot session");
        BotKnowledge.View view = knowledge.view();
        Optional<BotDecision> result;
        if (snapshot.activeTurn() && strategy instanceof DetectiveStrategy detective &&
                (difficulty == BotDifficulty.INSPECTOR || difficulty == BotDifficulty.MASTERMIND)) {
            var deduction = knowledge.deduce();
            if (difficulty == BotDifficulty.MASTERMIND && deduction.isPresent() && !deduction.get().inconsistent()
                    && deduction.get().certainTheory().isEmpty() && !Thread.currentThread().isInterrupted()) {
                result = detective.decide(snapshot, view, random, deduction, estimate());
            } else result = detective.decide(snapshot, view, random, deduction);
        } else result = strategy.decide(snapshot, view, random);
        result.ifPresent(d -> {
            if (!matchId.equals(d.matchId()) || d.playerId() != playerId || d.revision() != snapshot.revision() || !snapshot.allows(d.action(), knowledge.view().catalogue()))
                throw new IllegalStateException("Strategy returned an illegal decision");
        });
        return result;
    }
}
