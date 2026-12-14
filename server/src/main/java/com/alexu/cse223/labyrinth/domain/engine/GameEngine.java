package com.alexu.cse223.labyrinth.domain.engine;

import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.action.HeroAction;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.events.EffectAppliedEvent;
import com.alexu.cse223.labyrinth.domain.events.EnemyMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEndedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.GameStartedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroStatusEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.Compass;
import com.alexu.cse223.labyrinth.domain.model.Decoy;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Obstacle;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.Score;
import com.alexu.cse223.labyrinth.domain.rules.ContactOutcome;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Core turn-based game engine enforcing all normative labyrinth rules.
 *
 * <p>Exact 6-step turn sequence:
 * <ol>
 *   <li>Hero moves one cell (WALL or off-grid moves throw {@link IllegalArgumentException} without consuming a turn).</li>
 *   <li>Effects of the hero's new cell (EXIT, WELL, LOOPHOLE, enemy already present, GEM) are applied.</li>
 *   <li>Every enemy moves one cell according to its runtime {@code EnemyMovementStrategy}.</li>
 *   <li>Collisions between hero and enemies are re-checked.</li>
 *   <li>The world attempts to spawn a gem on a free FLOOR cell.</li>
 *   <li>Registered observers (including the HUD projector) are notified via domain events.</li>
 * </ol>
 *
 * <p>v2: step 1 is a {@link HeroAction} chosen by the {@link RuleSet} (MOVE only in CLASSIC), and the rule set's
 * {@code TurnMechanic}s hook into the turn. With the CLASSIC rule set the call order and the random draws are
 * identical to v1, so every seeded v1 replay is unchanged.
 *
 * <p>The engine never references the HUD or any presentation type: it only publishes
 * {@link GameEvent}s through a {@link GameEventPublisher}, so new observers need no change here.
 * All randomness is drawn from the session's {@link RandomSource}, in a fixed order, so a game
 * created with a given seed replays identically.
 */
public class GameEngine {
    private final GameEventPublisher eventPublisher;
    private final EntityFactory entityFactory;

    /**
     * Constructs a GameEngine decoupled from UI concerns via {@link GameEventPublisher}
     * and from concrete entity constructors via {@link EntityFactory}.
     *
     * @param eventPublisher domain event subject notifying observers
     * @param entityFactory  factory used for spawning dynamic gems
     * @throws IllegalArgumentException if either dependency is null
     */
    public GameEngine(GameEventPublisher eventPublisher, EntityFactory entityFactory) {
        if (eventPublisher == null || entityFactory == null) {
            throw new IllegalArgumentException("EventPublisher and EntityFactory must not be null");
        }
        this.eventPublisher = eventPublisher;
        this.entityFactory = entityFactory;
    }

    /**
     * Emits the initial {@link GameStartedEvent} when a session begins or restarts so
     * event-driven HUD observers initialize without polling {@link GameState}.
     *
     * @param state newly built game session
     */
    public void initializeSessionEvents(GameState state) {
        state.clearEvents();
        double bearing = Compass.computeNearestExitBearing(state.getMaze(), state.getHero().getPosition());
        String cardinal = Compass.bearingToCardinal(bearing);
        emit(state, new GameStartedEvent(
            state.getGameId(),
            state.getLevelId(),
            state.getHero().getPosition(),
            state.getHero().getLives(),
            bearing,
            cardinal
        ));
    }

    /**
     * Executes one full turn that moves the hero. Kept as the spec's original API; it is exactly
     * {@code playAction(state, new ActionSpec("MOVE", direction))}.
     *
     * @param state     active game session to mutate
     * @param direction movement direction chosen by the player
     * @return the updated {@link GameState}
     * @throws IllegalStateException    if the game is already WON or LOST
     * @throws IllegalArgumentException if state or direction is null, or the move is off-grid or into solid terrain
     */
    public GameState playTurn(GameState state, Direction direction) {
        return playAction(state, new ActionSpec("MOVE", direction));
    }

    /**
     * Executes one full turn for any action the active rule set offers.
     * The action is validated before anything is mutated, so a rejected action leaves the state,
     * the turn counter and the event list untouched and consumes no turn.
     *
     * @param state active game session to mutate
     * @param spec  what the player asked for
     * @return the updated {@link GameState}
     * @throws IllegalStateException    if the game is already WON or LOST
     * @throws IllegalArgumentException if state or spec is null, the action type is unknown or disabled
     *                                  in the rule set, or the action is illegal in the current state
     */
    public GameState playAction(GameState state, ActionSpec spec) {
        if (state == null || spec == null) {
            throw new IllegalArgumentException("GameState and ActionSpec must not be null");
        }
        if (state.isFinished()) {
            throw new IllegalStateException("Game is already finished with status: " + state.getStatus());
        }
        if (state.isTutorial() && "TUTORIAL_NEXT".equalsIgnoreCase(spec.type())) {
            state.clearEvents();
            if (state.getTutorialStep() == 3) {
                TutorialDirector.initStep(state, 4, entityFactory);
            }
            if (state.getRules().isDepths()) {
                emit(state, new HeroStatusEvent(state.getGameId(), state.getHero(), state.getRules().cfg()));
            }
            return state;
        }

        RuleSet rules = state.getRules();
        HeroAction action = rules.actions().create(spec);
        action.validate(state);                                   // before ANY mutation: an illegal action costs no turn

        if (!action.consumesTurn()) {
            state.clearEvents();
            action.execute(state, contextFor(state));
            if (rules.isDepths()) {
                emit(state, new HeroStatusEvent(state.getGameId(), state.getHero(), rules.cfg()));
            }
            return state;
        }

        TurnContext ctx = contextFor(state);
        state.clearEvents();
        state.incrementTurn();
        rules.mechanics().forEach(m -> m.onTurnStart(state, ctx));

        // Step 1: the hero acts (a move emits HeroMoved)
        Optional<Position> landed = action.execute(state, ctx);

        // Step 2: effects of the cell the hero landed on, only if the hero moved
        if (landed.isPresent()) {
            if (applyCellEffects(state)) {
                return state;
            }
            if (state.isTutorial()) {
                TutorialDirector.onHeroLanded(state, ctx);
            }
            rules.mechanics().forEach(m -> m.onHeroLanded(state, ctx));
        }

        // Step 3: every enemy moves one cell sequentially
        moveEnemies(state);

        // Step 4: re-check collisions after enemy movement
        if (checkEnemyCollisions(state)) {
            return state;
        }

        rules.mechanics().forEach(m -> m.onTurnEnd(state, ctx));
        if (state.isFinished()) {
            return state;                                         // a cave-in can end the game
        }

        if (state.isTutorial()) {
            if (TutorialDirector.checkStepCompletion(state, action, entityFactory)) {
                finishGame(state, GameStatus.WON);
                return state;
            }
        }

        // Step 5: world may spawn a gem
        trySpawnGem(state);

        // Step 6: notify observers; DEPTHS also publishes the hero's stats
        if (rules.isDepths()) {
            emit(state, new HeroStatusEvent(state.getGameId(), state.getHero(), rules.cfg()));
        }
        double finalBearing = Compass.computeNearestExitBearing(state.getMaze(), state.getHero().getPosition());
        emit(state, new TurnCompletedEvent(
            state.getGameId(),
            state.getTurnNumber(),
            state.getStatus(),
            finalBearing,
            Compass.bearingToCardinal(finalBearing)
        ));

        return state;
    }

    /** Builds the narrow view of the engine that actions and mechanics are allowed to use. */
    private TurnContext contextFor(GameState state) {
        return new TurnContext() {
            @Override
            public void emit(GameEvent event) {
                GameEngine.this.emit(state, event);
            }

            @Override
            public RandomSource rng() {
                return state.getRandomSource();
            }

            @Override
            public boolean loseLife(String cause) {
                return handleLifeLoss(state, cause);
            }
        };
    }

    /**
     * Applies the effect of the cell the hero just stepped on.
     *
     * @return true if the game ended during this step (the turn must stop immediately)
     */
    private boolean applyCellEffects(GameState state) {
        Hero hero = state.getHero();
        Maze maze = state.getMaze();
        Cell cell = maze.getCell(hero.getPosition());

        switch (cell.getType()) {
            case EXIT:
                if (state.isTutorial()) {
                    return false;
                }
                finishGame(state, GameStatus.WON);
                return true;

            case WELL:
                return handleLifeLoss(state, "WELL");

            case LOOPHOLE:
                Cell partner = cell.getPairedLoophole();
                if (partner == null) {
                    throw new IllegalStateException("Loophole at " + hero.getPosition() + " has no paired partner");
                }
                Position from = hero.getPosition();
                Position dest = partner.getPosition();
                hero.moveTo(dest); // Does NOT re-trigger partner loophole
                double teleportBearing = Compass.computeNearestExitBearing(maze, dest);
                emit(state, new TeleportedEvent(
                    state.getGameId(), from, dest,
                    teleportBearing, Compass.bearingToCardinal(teleportBearing)
                ));
                return false;

            case FLOOR:
            case ENTRANCE:
                // Check if hero walked directly onto an enemy standing here
                if (checkEnemyCollisions(state)) {
                    return true;
                }
                // If hero wasn't sent back to entrance by an enemy, collect any gem on this cell
                if (hero.getPosition().equals(cell.getPosition())) {
                    collectGemIfPresent(state);
                }
                return false;

            default:
                return false;
        }
    }

    private void collectGemIfPresent(GameState state) {
        Hero hero = state.getHero();
        for (Gem gem : state.getActiveGems()) {
            if (!gem.isCollected() && gem.getPosition().equals(hero.getPosition())) {
                gem.collect();
                hero.gainLife();
                hero.collectGem();
                emit(state, new GemCollectedEvent(
                    state.getGameId(),
                    gem.getPosition(),
                    hero.getLives(),
                    hero.getGemsCollected()
                ));
                state.getRules().mechanics().forEach(m -> m.onGemCollected(state, contextFor(state)));
                break;
            }
        }
        state.getActiveGems().removeIf(Gem::isCollected);
    }

    private void moveEnemies(GameState state) {
        List<Enemy> enemies = state.getEnemies();
        Position heroPos = state.getHero().getPosition();
        Decoy decoy = state.getDecoy();
        Position targetPos = decoy != null ? decoy.getPosition() : heroPos;

        for (int i = 0; i < enemies.size(); i++) {
            Enemy enemy = enemies.get(i);
            if (enemy.consumeStagger()) {
                continue;                                         // staggered enemies skip their move
            }
            Position oldPos = enemy.getPosition();

            // Gather live positions of all OTHER enemies and active obstacles so no two ever occupy the same cell
            List<Position> otherPositions = new ArrayList<>();
            for (int j = 0; j < enemies.size(); j++) {
                if (i != j) {
                    otherPositions.add(enemies.get(j).getPosition());
                }
            }
            for (Obstacle obstacle : state.getObstacles()) {
                if (obstacle.getTurnsLeft() > 0) {
                    otherPositions.add(obstacle.getPosition());
                }
            }

            boolean forcedParry = state.getHero().isBraced()
                    && decoy == null
                    && state.getMaze().getWalkableNeighboursForEnemy(oldPos).contains(heroPos);
            Position newPos = forcedParry
                    ? heroPos
                    : enemy.move(state.getMaze(), targetPos, otherPositions, state.getRandomSource());
            if (newPos.equals(heroPos)) {
                // A parry cancels the step here, before the enemies behind it move, so its cell stays taken
                state.getRules().contact().repelsApproach(state, enemy, contextFor(state));
            }
            Position endPos = enemy.getPosition();
            if (!oldPos.equals(endPos)) {
                emit(state, new EnemyMovedEvent(state.getGameId(), enemy.getId(), oldPos, endPos));
            }
            if (decoy != null && endPos.equals(decoy.getPosition())) {
                state.setDecoy(null);
                decoy = null;
                targetPos = heroPos;
            }
        }
    }

    /**
     * Resolves every enemy sharing the hero's cell through the rule set's contact strategy.
     * Only a {@link ContactOutcome#HERO_HIT} costs a life, and one check costs at most one life.
     *
     * @return true only if that cost the last life and the game is now LOST
     */
    private boolean checkEnemyCollisions(GameState state) {
        TurnContext ctx = contextFor(state);
        for (Enemy enemy : new ArrayList<>(state.getEnemies())) {   // a resolver may slay, so iterate a copy
            if (!enemy.getPosition().equals(state.getHero().getPosition())) {
                continue;
            }
            if (state.getRules().contact().resolve(state, enemy, ctx) == ContactOutcome.HERO_HIT) {
                return handleLifeLoss(state, "ENEMY");
            }
        }
        return false;
    }

    /**
     * Removes one life, returns the hero to the ENTRANCE and emits {@link LifeLostEvent}.
     *
     * @return true only if the hero has no lives left and the game is now LOST
     */
    private boolean handleLifeLoss(GameState state, String cause) {
        if (state.isTutorial()) {
            int step = state.getTutorialStep();
            TutorialDirector.initStep(state, step, entityFactory);
            Position respawn = state.getHero().getPosition();
            double bearing = Compass.computeNearestExitBearing(state.getMaze(), respawn);
            emit(state, new LifeLostEvent(
                state.getGameId(),
                state.getHero().getLives(),
                cause,
                respawn,
                bearing,
                Compass.bearingToCardinal(bearing)
            ));
            return false;
        }
        Hero hero = state.getHero();
        Maze maze = state.getMaze();
        Position entrance = maze.getEntrance();

        hero.loseLife();
        hero.moveTo(entrance);
        if (hero.isAlive() && hero.isCharacter("smasher")) {
            hero.addEffect(Effects.REVEAL_ENEMIES, 1);
            emit(state, new EffectAppliedEvent(state.getGameId(), Effects.REVEAL_ENEMIES, 1));
        }
        state.getRules().mechanics().forEach(m -> m.onLifeLost(state, contextFor(state), cause));

        double entranceBearing = Compass.computeNearestExitBearing(maze, entrance);
        emit(state, new LifeLostEvent(
            state.getGameId(),
            hero.getLives(),
            cause,
            entrance,
            entranceBearing,
            Compass.bearingToCardinal(entranceBearing)
        ));

        if (!hero.isAlive()) {
            finishGame(state, GameStatus.LOST);
            return true;
        }
        return false;
    }

    private void finishGame(GameState state, GameStatus outcome) {
        state.setStatus(outcome);
        Score score = computeScore(state);
        state.setFinalScore(score);

        double bearing = Compass.computeNearestExitBearing(state.getMaze(), state.getHero().getPosition());
        emit(state, new TurnCompletedEvent(
            state.getGameId(),
            state.getTurnNumber(),
            outcome,
            bearing,
            Compass.bearingToCardinal(bearing)
        ));
        emit(state, new GameEndedEvent(state.getGameId(), outcome, score));
    }

    private void trySpawnGem(GameState state) {
        if (state.isTutorial()) {
            return;
        }
        long activeCount = state.getActiveGems().stream().filter(g -> !g.isCollected()).count();
        if (activeCount >= state.getMaxGemsOnBoard()) {
            return;
        }
        if (state.getRandomSource().nextDouble() >= state.getGemSpawnProbability()) {
            return;
        }

        Set<Position> occupied = new HashSet<>();
        occupied.add(state.getHero().getPosition());
        state.getEnemies().forEach(e -> occupied.add(e.getPosition()));
        state.getActiveGems().stream()
            .filter(g -> !g.isCollected())
            .forEach(g -> occupied.add(g.getPosition()));

        List<Position> candidates = new ArrayList<>();
        for (Position floor : state.getMaze().getFloorPositions()) {
            if (!occupied.contains(floor)) {
                candidates.add(floor);
            }
        }

        if (!candidates.isEmpty()) {
            Position spawnPos = candidates.get(state.getRandomSource().nextInt(candidates.size()));
            Gem gem = entityFactory.createGem(spawnPos);
            state.getActiveGems().add(gem);
            emit(state, new GemSpawnedEvent(state.getGameId(), spawnPos));
        }
    }

    private Score computeScore(GameState state) {
        long elapsed = System.currentTimeMillis() - state.getStartTimeMs();
        return new Score(
            state.getHero().getGemsCollected(),
            state.getTurnNumber(),
            state.getHero().getLives(),
            elapsed
        );
    }

    private void emit(GameState state, GameEvent event) {
        state.addEvent(event);
        eventPublisher.publish(event);
    }
}
