package com.alexu.cse223.labyrinth.domain.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.creation.GameSessionBuilder;
import com.alexu.cse223.labyrinth.domain.creation.HazardPlacer;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.RandomWalkStrategy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A seed has to fix the whole game: the opening layout and everything that happens as the turns are played. */
class SeedReplayTest {

    private static final LevelProfile PROFILE = new LevelProfile("EASY", "Easy", "test", 3, RandomWalkStrategy::new);

    /** Starts a DEPTHS game on the arena and plays the same fixed inputs; returns what the player could observe, turn by turn. */
    private static List<String> playWith(long seed) {
        StubEntityFactory factory = new StubEntityFactory();
        GameState state = new GameSessionBuilder()
            .playerName("replay").maze(TestMazes.arena()).levelProfile(PROFILE).seed(seed)
            .gemSpawnProbability(0.3).maxGemsOnBoard(3).initialLives(3).maxLives(5)
            .entityFactory(factory).ruleSet(TestDoubles.depthsRules()).hazardPlacer(new HazardPlacer())
            .build();
        GameEngine engine = new GameEngine(new GameEventPublisher(), factory);

        List<String> trace = new ArrayList<>();
        trace.add(snapshot(state));
        Direction[] dirs = Direction.values();
        for (int turn = 0; turn < 60 && !state.isFinished(); turn++) {
            try {
                engine.playAction(state, new ActionSpec("MOVE", dirs[(turn * 5 + turn / 3) % dirs.length]));
            } catch (IllegalArgumentException blockedMove) {
                trace.add("blocked");
            }
            trace.add(snapshot(state));
        }
        return trace;
    }

    private static String snapshot(GameState s) {
        StringBuilder b = new StringBuilder("hero=" + s.getHero().getPosition() + " lives=" + s.getHero().getLives());
        for (Enemy e : s.getEnemies()) {
            b.append(' ').append(e.getId()).append('@').append(e.getPosition());
        }
        for (Pickup p : s.getPickups()) {
            b.append(" pickup").append(p.kind()).append(p.position());
        }
        for (Hazard h : s.getHazards()) {
            b.append(" rock").append(h.getPosition()).append(h.getTurnsLeft());
        }
        s.getActiveGems().forEach(g -> b.append(" gem").append(g.getPosition()));
        for (int y = 0; y < s.getMaze().getHeight(); y++) {
            for (int x = 0; x < s.getMaze().getWidth(); x++) {
                b.append(s.getMaze().getCell(TestDoubles.p(x, y)).getType().name().charAt(0));
            }
        }
        return b.toString();
    }

    @Test
    @DisplayName("the same seed and the same inputs replay the exact same game")
    void sameSeedReplaysIdentically() {
        assertEquals(playWith(12345L), playWith(12345L));
    }

    @Test
    @DisplayName("a different seed gives a different game")
    void differentSeedDiffers() {
        assertNotEquals(playWith(12345L), playWith(54321L));
    }
}
