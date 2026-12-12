package com.alexu.cse223.labyrinth.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.alexu.cse223.labyrinth.config.MazeBootstrap;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.repository.GameRegistry;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class GameFacadeTest {

    @Autowired
    private GameFacade facade;
    @Autowired
    private GameRegistry registry;
    @Autowired
    private MazeBootstrap bootstrap;

    @BeforeEach
    void loadMazes() {
        bootstrap.loadShippedMazes();
    }

    private GameState start(String ruleSet) {
        return facade.startGame("t", "catacombs-1", "EASY", 42L, ruleSet);
    }

    @Test
    void defaultRuleSetIsClassic() {
        assertEquals("CLASSIC",
            facade.startGame("t", "catacombs-1", "EASY", 42L).getRules().id());
        assertEquals("CLASSIC", start(null).getRules().id());
        assertEquals("CLASSIC", start("  ").getRules().id());
        assertEquals("DEPTHS", start(" depths ").getRules().id());
    }

    @Test
    void restartKeepsRuleSetAndSettings() {
        for (String ruleSet : new String[] {"CLASSIC", "DEPTHS"}) {
            GameState first = start(ruleSet);
            GameState second = facade.restart(first.getGameId());
            assertNotEquals(first.getGameId(), second.getGameId());
            assertNotSame(first.getMaze(), second.getMaze());
            assertEquals(ruleSet, second.getRules().id());
            assertEquals(first.getSeed(), second.getSeed());
            assertEquals(first.getLevelId(), second.getLevelId());
            assertEquals(first.getPlayerName(), second.getPlayerName());
        }
    }

    @Test
    void brokenWallStaysInsideItsSession() {
        Position wall = new Position(6, 1);
        GameState first = start("DEPTHS");
        GameState second = start("DEPTHS");
        CellType before = second.getMaze().getCell(wall).getType();

        // The hazard placer may already have cracked this wall.
        if (first.getMaze().getCell(wall).getType() == CellType.WALL) {
            first.getMaze().setCellType(wall, CellType.CRACKED_WALL);
        }
        first.getEnemies().clear();
        first.getHero().moveTo(new Position(5, 1));
        first.getHero().setPickaxeCharges(3);
        facade.act(first.getGameId(), "STRIKE", null);

        assertEquals(CellType.FLOOR, first.getMaze().getCell(wall).getType());
        assertEquals(before, second.getMaze().getCell(wall).getType());
        assertEquals(CellType.WALL, registry.getMaze("catacombs-1").getCell(wall).getType());
        GameState restarted = facade.restart(first.getGameId());
        assertEquals(before, restarted.getMaze().getCell(wall).getType());
    }

    @Test
    void moveAndActAdvanceTurns() {
        GameState state = start("CLASSIC");
        state.getEnemies().clear();
        facade.move(state.getGameId(), Direction.RIGHT);
        facade.act(state.getGameId(), new ActionSpec("MOVE", Direction.RIGHT));
        assertEquals(2, facade.getGameState(state.getGameId()).getTurnNumber());
        assertEquals(3, facade.getHud(state.getGameId()).getPosition().getX());
        assertNull(facade.getHud(state.getGameId()).getStatus());
    }

    @Test
    void invalidRequestsThrow() {
        String id = start("CLASSIC").getGameId();
        assertThrows(IllegalArgumentException.class, () -> start("CHAOS"));
        assertThrows(IllegalArgumentException.class,
            () -> facade.startGame("t", "catacombs-1", "NIGHTMARE", 1L));
        assertThrows(NoSuchElementException.class,
            () -> facade.startGame("t", "nowhere", "EASY", 1L));
        assertThrows(IllegalArgumentException.class, () -> facade.act(id, null));
        assertThrows(IllegalArgumentException.class, () -> facade.act(id, null, null));
        assertThrows(IllegalArgumentException.class, () -> facade.act(id, " ", null));
    }

    @Test
    void finishedGameRejectsTurns() {
        GameState state = start("CLASSIC");
        state.setStatus(GameStatus.LOST);
        assertThrows(IllegalStateException.class,
            () -> facade.move(state.getGameId(), Direction.RIGHT));
    }

    @Test
    void deletedGameIsGone() {
        String id = start("DEPTHS").getGameId();
        facade.deleteGame(id);
        assertThrows(NoSuchElementException.class, () -> facade.getGameState(id));
        assertThrows(NoSuchElementException.class, () -> facade.getHud(id));
        assertThrows(NoSuchElementException.class, () -> facade.restart(id));
        assertThrows(NoSuchElementException.class, () -> facade.deleteGame(id));
    }

    @Test
    void listsCatalogue() {
        assertEquals(3, facade.listLevels().size());
        assertEquals(1, facade.listMazes().stream()
            .filter(m -> m.getId().equals("catacombs-3")).count());
    }
}
