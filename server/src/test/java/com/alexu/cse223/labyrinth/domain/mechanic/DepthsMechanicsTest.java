package com.alexu.cse223.labyrinth.domain.mechanic;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestDoubles.EventLog;
import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.ArtifactChargedEvent;
import com.alexu.cse223.labyrinth.domain.events.CaveInStruckEvent;
import com.alexu.cse223.labyrinth.domain.events.EffectAppliedEvent;
import com.alexu.cse223.labyrinth.domain.events.EffectExpiredEvent;
import com.alexu.cse223.labyrinth.domain.events.EnemyRespawnedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.PickupCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.PickupSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DepthsMechanicsTest {

    private static final DepthsConfig CFG = TestDoubles.CFG;

    @Test
    @DisplayName("CooldownAndEffectMechanic ticks cooldowns, drops parry stance, and expires finished effects")
    void cooldownAndEffect_ticksAndExpiresEffects() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().setDashCooldown(2);
        s.getHero().setBraced(true);
        s.getHero().addEffect(Effects.SUN_BLESSED, 1);
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new CooldownAndEffectMechanic().onTurnStart(s, ctx);

        assertEquals(1, s.getHero().getDashCooldown());
        assertFalse(s.getHero().isBraced());
        assertFalse(s.getHero().hasEffect(Effects.SUN_BLESSED));
        assertEquals(Effects.SUN_BLESSED, ctx.first(EffectExpiredEvent.class).getId());
    }

    @Test
    @DisplayName("PickupMechanic collects PICKAXE and grants pickaxe charges")
    void pickupMechanic_collectsPickaxe() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().moveTo(p(2, 1));
        s.getPickups().add(new Pickup(PickupKind.PICKAXE, p(2, 1)));
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new PickupMechanic(CFG).onHeroLanded(s, ctx);

        assertEquals(CFG.pickaxeCharges(), s.getHero().getPickaxeCharges());
        assertTrue(s.getPickups().isEmpty());
        assertEquals("PICKAXE", ctx.first(PickupCollectedEvent.class).getKind());
    }

    @Test
    @DisplayName("PickupMechanic collects ANKH and applies SUN_BLESSED effect")
    void pickupMechanic_collectsAnkh() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().moveTo(p(3, 1));
        s.getPickups().add(new Pickup(PickupKind.ANKH, p(3, 1)));
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new PickupMechanic(CFG).onHeroLanded(s, ctx);

        assertTrue(s.getPickups().isEmpty());
        assertTrue(s.getHero().hasEffect(Effects.SUN_BLESSED));
        assertEquals(List.of("PickupCollected", "EffectApplied"), ctx.types());
        assertEquals(Effects.SUN_BLESSED, ctx.first(EffectAppliedEvent.class).getId());
    }

    @Test
    @DisplayName("RiftChargeMechanic increments Rift Gun charges on gem collection")
    void riftCharge_addsCharge() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().moveTo(p(2, 1));
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new RiftChargeMechanic(CFG).onGemCollected(s, ctx);

        assertEquals(1, s.getHero().getRiftCharges());
        assertEquals(1, ctx.first(ArtifactChargedEvent.class).getCharges());
    }

    @Test
    @DisplayName("RiftChargeMechanic does not exceed riftMax capacity")
    void riftCharge_respectsMaxCap() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().addRift(CFG.riftMax(), CFG.riftMax());
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new RiftChargeMechanic(CFG).onGemCollected(s, ctx);

        assertEquals(CFG.riftMax(), s.getHero().getRiftCharges());
        assertTrue(ctx.events.isEmpty());
    }

    @Test
    @DisplayName("CaveInMechanic warns scheduled cells on the first cave-in turn")
    void caveIn_warnsOnSchedule() {
        GameEventPublisher pub = new GameEventPublisher();
        EventLog log = new EventLog();
        pub.subscribe(log);
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());
        DepthsConfig fastCaveIn = new DepthsConfig(
            6, 3, 3, 2, 3, 3, 3, 1, 4, 0.0, 6, 8,
            1, 9, 14, 2, 2, 3, 8, 6);
        GameState s = TestDoubles.state(TestMazes.arena(), new SeededRandomSource(42L), 0.0, 3, List.of(), List.of());
        s.setRules(new RuleSetRegistry().depths(fastCaveIn, new StubEntityFactory()));
        s.setNextCaveInTurn(1);

        engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));

        assertEquals(2, s.getHazards().size());
        assertEquals(2, s.getHazards().get(0).getTurnsLeft());
        assertTrue(log.types().contains("CaveInWarned"));
    }

    @Test
    @DisplayName("CaveInMechanic collapses warned cells, crushes hero underneath, and triggers LampGutterMechanic")
    void caveIn_collapsesAndAppliesLampGutter() {
        GameEventPublisher pub = new GameEventPublisher();
        EventLog log = new EventLog();
        pub.subscribe(log);
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());
        GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(), List.of());
        s.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        s.setNextCaveInTurn(50);
        s.getHazards().add(new Hazard(p(4, 4), 1));
        s.getHero().moveTo(p(4, 4));

        engine.playAction(s, new ActionSpec("PARRY", null));

        assertTrue(s.getHazards().isEmpty());
        assertEquals(CellType.RUBBLE, s.getMaze().getCell(p(4, 4)).getType());
        assertTrue(log.first(CaveInStruckEvent.class).isCrushedHero());
        assertTrue(log.first(CaveInStruckEvent.class).isDust());
        assertEquals(2, s.getHero().getLives());
        assertTrue(s.getHero().hasEffect(Effects.LAMP_GUTTER));
        assertTrue(log.types().contains("EffectApplied"));
    }

    @Test
    @DisplayName("CaveInMechanic ends game on last life without applying LampGutter afterwards")
    void caveIn_endsGameOnLastLife() {
        GameEventPublisher pub = new GameEventPublisher();
        EventLog log = new EventLog();
        pub.subscribe(log);
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());
        GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(), List.of());
        s.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        s.setNextCaveInTurn(50);
        s.getHero().loseLife();
        s.getHero().loseLife();
        s.getHero().moveTo(p(4, 4));
        s.getHazards().add(new Hazard(p(4, 4), 1));

        engine.playAction(s, new ActionSpec("PARRY", null));

        assertEquals(GameStatus.LOST, s.getStatus());
        assertTrue(log.types().contains("GameEnded"));
        assertFalse(log.types().contains("EffectApplied"));
    }

    @Test
    @DisplayName("CaveInMechanic displaces an enemy standing on a collapsing cell when a neighbour is free")
    void caveIn_displacesEnemyOnCollapse() {
        GameEventPublisher pub = new GameEventPublisher();
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());
        GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(enemy("e1", 5, 5)), List.of());
        s.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        s.setNextCaveInTurn(50);
        s.getHazards().add(new Hazard(p(5, 5), 1));

        engine.playAction(s, new ActionSpec("PARRY", null));

        assertEquals(1, s.getEnemies().size());
        assertEquals(p(5, 4), s.getEnemies().get(0).getPosition());
    }

    @Test
    @DisplayName("CaveInMechanic slays a boxed-in enemy caught on a collapsing cell")
    void caveIn_slaysBoxedInEnemyOnCollapse() {
        GameEventPublisher pub = new GameEventPublisher();
        EventLog log = new EventLog();
        pub.subscribe(log);
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());
        GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(enemy("trapped", 1, 2), enemy("blocker", 2, 2)), List.of());
        s.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        s.setNextCaveInTurn(50);
        s.getMaze().setCellType(p(1, 3), CellType.RUBBLE);
        s.getHazards().add(new Hazard(p(1, 2), 1));

        engine.playAction(s, new ActionSpec("PARRY", null));

        assertEquals(1, s.getEnemies().size());
        assertEquals(1, s.getRespawns().size());
        assertTrue(log.types().contains("EnemySlain"));
    }

    @Test
    @DisplayName("AnkhSpawnMechanic skips spawning when probability roll fails")
    void ankhSpawn_skipsWhenRollFails() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        CapturingContext ctx = new CapturingContext(new ScriptedRandom(new double[] { 0.5 }, new int[0]));

        new AnkhSpawnMechanic(CFG).onTurnEnd(s, ctx);

        assertTrue(s.getPickups().isEmpty());
        assertTrue(ctx.events.isEmpty());
    }

    @Test
    @DisplayName("AnkhSpawnMechanic spawns one Ankh and emits PickupSpawned when roll succeeds")
    void ankhSpawn_spawnsWhenRollSucceeds() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        TurnContext mockCtx = mock(TurnContext.class);
        RandomSource mockRng = mock(RandomSource.class);
        when(mockCtx.rng()).thenReturn(mockRng);
        when(mockRng.nextDouble()).thenReturn(0.01);
        when(mockRng.nextInt(org.mockito.ArgumentMatchers.anyInt())).thenReturn(0);

        new AnkhSpawnMechanic(CFG).onTurnEnd(s, mockCtx);

        assertEquals(1, s.getPickups().size());
        assertEquals(PickupKind.ANKH, s.getPickups().get(0).kind());
        verify(mockCtx).emit(any(PickupSpawnedEvent.class));
    }

    @Test
    @DisplayName("AnkhSpawnMechanic skips spawning while an Ankh is already on the board")
    void ankhSpawn_skipsDuplicateAnkh() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getPickups().add(new Pickup(PickupKind.ANKH, p(4, 4)));
        CapturingContext ctx = new CapturingContext(new ScriptedRandom(new double[] { 0.01 }, new int[] { 0 }));

        new AnkhSpawnMechanic(CFG).onTurnEnd(s, ctx);

        assertEquals(1, s.getPickups().size());
        assertTrue(ctx.events.isEmpty());
    }

    @Test
    @DisplayName("EnemyRespawnMechanic defers respawning while the spawn cell is occupied")
    void enemyRespawn_defersWhileSpawnOccupied() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        Enemy slain = enemy("shade", 5, 5);
        s.slay(slain, 1);
        s.getHero().moveTo(p(5, 5));
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new EnemyRespawnMechanic().onTurnEnd(s, ctx);

        assertTrue(s.getEnemies().isEmpty());
        assertEquals(0, s.getRespawns().get(0).getTurnsLeft());
    }

    @Test
    @DisplayName("EnemyRespawnMechanic returns slain enemies to their spawn cell with stagger cleared")
    void enemyRespawn_returnsEnemyWhenFree() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        Enemy slain = enemy("shade", 5, 5);
        slain.stagger(2);
        slain.moveTo(p(7, 7));
        s.slay(slain, 1);
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new EnemyRespawnMechanic().onTurnEnd(s, ctx);

        assertEquals(1, s.getEnemies().size());
        assertTrue(s.getRespawns().isEmpty());
        assertEquals(p(5, 5), slain.getPosition());
        assertEquals(0, slain.getStaggered());
        assertEquals("shade", ctx.first(EnemyRespawnedEvent.class).getEnemyId());
    }
}
