package game.ai.core;

import game.ai.knowledge.BotKnowledge;
import game.ai.deduction.DeductionEngine.DeductionResult;
import game.ai.deduction.ProbabilityEngine.Report;
import game.ai.knowledge.BotKnowledge.OwnershipSnapshot;
import game.ai.knowledge.BotKnowledge.RefutationObservation;
import game.ai.model.*;
import game.ai.strategy.*;
import java.util.*;

// El identificador de partida evita reutilizar accidentalmente un
// detective en otra sesión.
// El identificador de jugador vincula las decisiones a su ficha.
// La dificultad se fija al construir el objeto y determina la
// estrategia que se empleará.
// Los campos finales impiden sustituir esas referencias durante la
// partida.
// Representa a un detective artificial asociado a una partida y a un jugador concretos.
// Mantiene separado el conocimiento adquirido de la estrategia que decide las acciones.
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
        // Las cartas propias y las pistas públicas constituyen la información
        // inicial del detective.
        // El conocimiento se actualiza posteriormente mediante observaciones
        // de cartas, salas y sospechas aceptadas.
        // El constructor abreviado delega en el constructor completo con
        // tamaños de mano ausentes.
        // Sin tamaños de mano se utiliza el modelo básico de conocimiento.
        // Cuando están disponibles, se incorporan las restricciones de posesión de cartas.
        knowledge = handSizes == null ? new BotKnowledge(catalogue, ownCards, publicClues)
                : new BotKnowledge(catalogue, ownCards, publicClues, playerId, handSizes);
        strategy = switch (difficulty) { case ROOKIE -> new RookieStrategy(); case DETECTIVE, INSPECTOR, MASTERMIND -> new DetectiveStrategy(); };
        random = new Random(seed);
        decisionSeed = seed;
        // El generador de decisiones ordinarias conserva su estado entre
        // llamadas.
        // En modo determinista se crea otro generador a partir de la semilla
        // inicial y de la revisión.
        // Así se puede reproducir la elección sin depender del número de
        // consultas anteriores.
        // Se deriva una semilla distinta para las estimaciones probabilísticas.
        // Así, las consultas de probabilidad no consumen el generador de decisiones.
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
        // Los métodos sincronizados serializan las consultas y las
        // actualizaciones de conocimiento realizadas sobre la misma instancia.
        // Antes de decidir se comprueba que la instantánea pertenezca a la
        // partida y al jugador correctos.
        // La estrategia recibe una vista del conocimiento del bot, no la solución secreta de la partida.
        // Esta separación permite cambiar de estrategia sin cambiar el origen de las evidencias.
        BotKnowledge.View view = knowledge.view();
        Optional<BotDecision> result;
        if (snapshot.activeTurn() && strategy instanceof DetectiveStrategy detective &&
                (difficulty == BotDifficulty.INSPECTOR || difficulty == BotDifficulty.MASTERMIND)) {
            // La dificultad inicial utiliza RookieStrategy y las otras
            // dificultades comparten DetectiveStrategy.
            // Inspector puede aprovechar la deducción; Mastermind añade
            // probabilidades cuando la deducción todavía no determina una teoría y
            // no es inconsistente.
            // Los niveles avanzados complementan la estrategia con deducción lógica.
            // La estimación probabilística solo se solicita en el nivel máximo si todavía hay incertidumbre
            // y el cálculo no ha sido interrumpido.
            var deduction = knowledge.deduce();
            if (difficulty == BotDifficulty.MASTERMIND && deduction.isPresent() && !deduction.get().inconsistent()
                    && deduction.get().certainTheory().isEmpty() && !Thread.currentThread().isInterrupted()) {
                result = detective.decide(snapshot, view, random, deduction, estimate());
            } else result = detective.decide(snapshot, view, random, deduction);
        } else result = strategy.decide(snapshot, view, random);
        // Una respuesta Optional vacía representa la ausencia de una decisión.
        // En caso de respuesta presente, una revisión distinta o una acción no
        // autorizada indican un error de la estrategia y provocan una
        // excepción.
        // Se valida la decisión antes de devolverla al motor de la partida.
        // El identificador, la revisión y las acciones permitidas deben coincidir con la instantánea recibida.
        result.ifPresent(d -> {
            if (!matchId.equals(d.matchId()) || d.playerId() != playerId || d.revision() != snapshot.revision() || !snapshot.allows(d.action(), knowledge.view().catalogue()))
                throw new IllegalStateException("Strategy returned an illegal decision");
        });
        return result;
    }
}
