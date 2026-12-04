package game.ai.strategy;

import game.ai.knowledge.BotKnowledge;
import game.ai.model.*;
import java.util.*;
import java.util.random.RandomGenerator;

final class StrategySupport {
    private StrategySupport() {}
    static <T> T pick(List<T> values, RandomGenerator random) { return values.get(random.nextInt(values.size())); }
    static CardRef candidate(BotKnowledge.View knowledge, CardKind kind, RandomGenerator random) {
        List<CardRef> candidates = knowledge.candidates(kind);
        return pick(candidates.isEmpty() ? knowledge.catalogue().cards(kind) : candidates, random);
    }
    static Theory accusation(BotKnowledge.View knowledge, RandomGenerator random) {
        return knowledge.certainTheory().orElseGet(() -> new Theory(candidate(knowledge, CardKind.ACTOR, random),
                candidate(knowledge, CardKind.WEAPON, random), candidate(knowledge, CardKind.ROOM, random)));
    }
    static List<MoveOption> safeMoves(BotSnapshot state, BotKnowledge.View knowledge) {
        if (knowledge.certainTheory().isPresent()) {
            List<MoveOption> accusations = state.moves().stream().filter(MoveOption::accusationRoom).toList();
            if (!accusations.isEmpty()) return accusations;
        }
        return state.moves().stream().filter(m -> !m.accusationRoom()).toList();
    }
    static Optional<Theory> suggestion(BotSnapshot state, BotKnowledge.View knowledge, RandomGenerator random, boolean smart) {
        var room = knowledge.catalogue().room(state.currentRoom());
        if (room.isEmpty()) return Optional.empty();
        if (!smart) return Optional.of(new Theory(pick(knowledge.catalogue().cards(CardKind.ACTOR), random),
                pick(knowledge.catalogue().cards(CardKind.WEAPON), random), room.get()));
        List<Theory> best = new ArrayList<>();
        int bestScore = Integer.MIN_VALUE;
        for (CardRef actor : knowledge.catalogue().cards(CardKind.ACTOR)) {
            for (CardRef weapon : knowledge.catalogue().cards(CardKind.WEAPON)) {
                Theory theory = new Theory(actor, weapon, room.get());
                int score = (knowledge.excluded().contains(actor) ? 0 : 3) + (knowledge.excluded().contains(weapon) ? 0 : 3)
                        - (knowledge.attempted().contains(theory) ? 8 : 0);
                if (score > bestScore) { best.clear(); bestScore = score; }
                if (score == bestScore) best.add(theory);
            }
        }
        return Optional.of(pick(best, random));
    }
}
