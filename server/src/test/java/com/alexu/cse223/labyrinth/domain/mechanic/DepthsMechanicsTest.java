package com.alexu.cse223.labyrinth.domain.mechanic;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestDoubles.EventLog;
import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.ArtifactChargedEvent;
import com.alexu.cse223.labyrinth.domain.events.CaveInStruckEvent;
import com.alexu.cse223.labyrinth.domain.events.CaveInWarnedEvent;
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
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DepthsMechanicsTest {

    private static final DepthsConfig CFG = TestDoubles.CFG;

    @Test
    @DisplayName("CooldownAndEffectMechanic ticks cooldowns and emits EffectExpired when effects finish")
    void ticksCooldownsAndExpiresEffects() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().setDashCooldown(2);
        s.getHero().setBraced(true);
        s.getHero().addEffect(Effects.SUN_BLESSED, 1);
        CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());

        new CooldownAndEffectMechanic().onTurnStart(s, ctx);

        assertEquals(1, s.getHero().getDashCooldown());
        assertFalse(s.getHero().isBraced());
        assertFalse(s.getHero().hasEffect(Effects.SUN_BLESSED));
        assertEquals(1, ctx.events.size());
        assertEquals(Effects.SUN_BLESSED, ctx.first(EffectExpiredEvent.class).getId());
    }

    @Test
    @DisplayName("PickupMechanic collects PICKAXE and ANKH pickups with events and effects")
    void collectsPickups() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().moveTo(p(2, 1));
        s.getPickups().add(new Pickup(PickupKind.PICKAXE, p(2, 1)));
        s.getPickups().add(new Pickup(PickupKind.ANKH, p(3, 1)));

        PickupMechanic mechanic = new PickupMechanic(CFG);
        CapturingContext ctx1 = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onHeroLanded(s, ctx1);

        assertEquals(CFG.pickaxeCharges(), s.getHero().getPickaxeCharges());
        assertEquals(1, s.getPickups().size());
        assertEquals("PICKAXE", ctx1.first(PickupCollectedEvent.class).getKind());

        s.getHero().moveTo(p(3, 1));
        CapturingContext ctx2 = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onHeroLanded(s, ctx2);

        assertTrue(s.getPickups().isEmpty());
        assertTrue(s.getHero().hasEffect(Effects.SUN_BLESSED));
        assertEquals(List.of("PickupCollected", "EffectApplied"), ctx2.types());
        assertEquals(Effects.SUN_BLESSED, ctx2.first(EffectAppliedEvent.class).getId());
    }

    @Test
    @DisplayName("RiftChargeMechanic charges the Rift Gun on gem collection up to riftMax")
    void chargesRiftGun() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        s.getHero().moveTo(p(2, 1));
        RiftChargeMechanic mechanic = new RiftChargeMechanic(CFG);

        for (int i = 1; i <= CFG.riftMax(); i++) {
            CapturingContext ctx = new CapturingContext(ScriptedRandom.quiet());
            mechanic.onGemCollected(s, ctx);
            assertEquals(i, s.getHero().getRiftCharges());
            assertEquals(i, ctx.first(ArtifactChargedEvent.class).getCharges());
        }

        // Already at cap: no extra event.
        CapturingContext cappedCtx = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onGemCollected(s, cappedCtx);
        assertEquals(CFG.riftMax(), s.getHero().getRiftCharges());
        assertTrue(cappedCtx.events.isEmpty());
    }

    @Test
    @DisplayName("CaveInMechanic warns on schedule, collapses into RUBBLE, crushes hero, and triggers LampGutterMechanic")
    void caveInLifecycleAndLampGutter() {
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

        // Turn 1: warns 2 cells with 2 turns left.
        engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));
        assertEquals(2, s.getHazards().size());
        assertEquals(2, s.getHazards().get(0).getTurnsLeft());
        assertTrue(log.types().contains("CaveInWarned"));

        // Turn 2: ticks warning down to 1.
        log.clear();
        engine.playAction(s, new ActionSpec("MOVE", Direction.LEFT));
        assertEquals(1, s.getHazards().get(0).getTurnsLeft());
        assertFalse(log.types().contains("CaveInStruck"));

        // Position hero right next to the first hazard so dust reaches hero on collapse.
        Hazard target = s.getHazards().get(0);
        s.getHero().moveTo(target.getPosition());
        // Step 1 cell away if in bounds, or crush hero if standing on it.
        log.clear();
        engine.playAction(s, new ActionSpec("PARRY", null));

        assertTrue(s.getHazards().isEmpty());
        assertEquals(CellType.RUBBLE, s.getMaze().getCell(target.getPosition()).getType());
        assertTrue(log.types().contains("CaveInStruck"));
        assertTrue(log.first(CaveInStruckEvent.class).isCrushedHero());
        assertTrue(log.first(CaveInStruckEvent.class).isDust());
        assertEquals(2, s.getHero().getLives());
        assertTrue(s.getHero().hasEffect(Effects.LAMP_GUTTER));
        assertTrue(log.types().contains("EffectApplied"));
        assertEquals(fastCaveIn.gutterRadius(), s.getHero().lampRadius(fastCaveIn));
    }

    @Test
    @DisplayName("CaveInMechanic ends the game on last life without applying LampGutter afterwards")
    void caveInCanEndGame() {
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
    @DisplayName("CaveInMechanic displaces or slays enemies caught on a collapsing cell")
    void caveInDisplacesOrSlaysEnemies() {
        GameEventPublisher pub = new GameEventPublisher();
        EventLog log = new EventLog();
        pub.subscribe(log);
        GameEngine engine = new GameEngine(pub, new StubEntityFactory());

        // Boxed-in enemy at (1,2) when (1,2) collapses and (2,2) is blocked -> displaced vs slain.
        GameState displaced = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(enemy("e1", 5, 5)), List.of());
        displaced.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        displaced.setNextCaveInTurn(50);
        displaced.getHazards().add(new Hazard(p(5, 5), 1));
        engine.playAction(displaced, new ActionSpec("PARRY", null));
        assertEquals(1, displaced.getEnemies().size());
        assertEquals(p(5, 4), displaced.getEnemies().get(0).getPosition());

        GameState boxed = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(enemy("trapped", 1, 2), enemy("blocker", 2, 2)), List.of());
        boxed.setRules(new RuleSetRegistry().depths(CFG, new StubEntityFactory()));
        boxed.setNextCaveInTurn(50);
        // Hero stands at (1,1), enemy "trapped" at (1,2), "blocker" at (2,2), (1,3) becomes rubble too:
        boxed.getMaze().setCellType(p(1, 3), CellType.RUBBLE);
        boxed.getHazards().add(new Hazard(p(1, 2), 1));
        engine.playAction(boxed, new ActionSpec("PARRY", null));
        assertEquals(1, boxed.getEnemies().size());
        assertEquals(1, boxed.getRespawns().size());
        assertTrue(log.types().contains("EnemySlain"));
    }

    @Test
    @DisplayName("AnkhSpawnMechanic spawns at most one Ankh on free floor cells when roll succeeds")
    void spawnsAnkh() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        AnkhSpawnMechanic mechanic = new AnkhSpawnMechanic(CFG);

        CapturingContext missCtx = new CapturingContext(new ScriptedRandom(new double[] { 0.5 }, new int[0]));
        mechanic.onTurnEnd(s, missCtx);
        assertTrue(s.getPickups().isEmpty());

        CapturingContext hitCtx = new CapturingContext(new ScriptedRandom(new double[] { 0.01 }, new int[] { 0 }));
        mechanic.onTurnEnd(s, hitCtx);
        assertEquals(1, s.getPickups().size());
        assertEquals(PickupKind.ANKH, s.getPickups().get(0).kind());
        assertTrue(hitCtx.first(PickupSpawnedEvent.class) != null);

        // Second turn while an Ankh is already on board: does not spawn a duplicate.
        CapturingContext secondCtx = new CapturingContext(new ScriptedRandom(new double[] { 0.01 }, new int[] { 0 }));
        mechanic.onTurnEnd(s, secondCtx);
        assertEquals(1, s.getPickups().size());
        assertTrue(secondCtx.events.isEmpty());
    }

    @Test
    @DisplayName("EnemyRespawnMechanic respawns slain enemies at their spawn cell when free and walkable")
    void respawnsSlainEnemies() {
        GameState s = TestDoubles.depthsState(TestMazes.arena());
        Enemy slain = enemy("shade", 5, 5);
        slain.stagger(2);
        slain.moveTo(p(7, 7));
        s.slay(slain, 2);

        EnemyRespawnMechanic mechanic = new EnemyRespawnMechanic();
        CapturingContext ctx1 = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onTurnEnd(s, ctx1);
        assertTrue(s.getEnemies().isEmpty());
        assertEquals(1, s.getRespawns().get(0).getTurnsLeft());

        // Block spawn cell with hero on turn 2: respawn waits until spawn cell is free.
        s.getHero().moveTo(p(5, 5));
        CapturingContext ctx2 = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onTurnEnd(s, ctx2);
        assertTrue(s.getEnemies().isEmpty());
        assertEquals(0, s.getRespawns().get(0).getTurnsLeft());

        // Move hero away: enemy respawns cleanly with cleared stagger.
        s.getHero().moveTo(p(1, 1));
        CapturingContext ctx3 = new CapturingContext(ScriptedRandom.quiet());
        mechanic.onTurnEnd(s, ctx3);
        assertEquals(1, s.getEnemies().size());
        assertTrue(s.getRespawns().isEmpty());
        assertEquals(p(5, 5), slain.getPosition());
        assertEquals(0, slain.getStaggered());
        assertEquals("shade", ctx3.first(EnemyRespawnedEvent.class).getEnemyId());
    }
}
