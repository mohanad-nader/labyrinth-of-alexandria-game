package com.alexu.cse223.labyrinth.domain.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.domain.events.RiftFiredEvent.Bolt;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Shove;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.Score;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GameEventPublisherTest {

    private static final DepthsConfig CFG = DepthsConfig.defaults();

    private static Position p(int x, int y) {
        return new Position(x, y);
    }

    private static List<String> keys(GameEvent e) {
        return new ArrayList<>(e.payload().keySet());
    }

    /** Listener that records what it receives, tagged with its own name so ordering across listeners is visible. */
    private static final class Recorder implements GameEventListener {
        private final String name;
        private final List<String> shared;
        private final List<GameEvent> own = new ArrayList<>();

        Recorder(String name, List<String> shared) {
            this.name = name;
            this.shared = shared;
        }

        @Override
        public void onEvent(GameEvent event) {
            own.add(event);
            shared.add(name + ":" + event.getType());
        }
    }

    private GameEventPublisher publisher;
    private List<String> trail;

    @BeforeEach
    void setUp() {
        publisher = new GameEventPublisher();
        trail = new ArrayList<>();
    }

    // ================================================================== subscribe / unsubscribe / order

    @Nested
    @DisplayName("subscription and dispatch")
    class Dispatch {

        @Test
        @DisplayName("a new publisher has no listeners and publishing to nobody is harmless")
        void empty() {
            assertEquals(0, publisher.getListenerCount());
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
        }

        @Test
        @DisplayName("a subscribed listener receives the exact event instance that was published")
        void deliversSameInstance() {
            Recorder r = new Recorder("A", trail);
            publisher.subscribe(r);
            GameEvent e = new GemSpawnedEvent("g", p(2, 3));
            publisher.publish(e);
            assertEquals(1, r.own.size());
            assertSame(e, r.own.get(0));
        }

        @Test
        @DisplayName("listeners are called in subscription order for every event")
        void subscriptionOrder() {
            publisher.subscribe(new Recorder("A", trail));
            publisher.subscribe(new Recorder("B", trail));
            publisher.subscribe(new Recorder("C", trail));
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            publisher.publish(new EnemyMovedEvent("g", "e1", p(1, 1), p(1, 2)));
            assertEquals(List.of("A:GemSpawned", "B:GemSpawned", "C:GemSpawned",
                                 "A:EnemyMoved", "B:EnemyMoved", "C:EnemyMoved"), trail);
        }

        @Test
        @DisplayName("events reach a listener in the order they were published")
        void eventOrderPreserved() {
            Recorder r = new Recorder("A", trail);
            publisher.subscribe(r);
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            publisher.publish(new GemCollectedEvent("g", p(1, 1), 4, 1));
            publisher.publish(new TurnCompletedEvent("g", 1, GameStatus.IN_PROGRESS, 90.0, "E"));
            assertEquals(List.of("A:GemSpawned", "A:GemCollected", "A:TurnCompleted"), trail);
        }

        @Test
        @DisplayName("subscribing the same listener twice, or null, is ignored")
        void duplicateAndNullIgnored() {
            Recorder r = new Recorder("A", trail);
            publisher.subscribe(r);
            publisher.subscribe(r);
            publisher.subscribe(null);
            assertEquals(1, publisher.getListenerCount());
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            assertEquals(1, r.own.size());
        }

        @Test
        @DisplayName("an unsubscribed listener hears nothing more; the others are unaffected")
        void unsubscribe() {
            Recorder a = new Recorder("A", trail);
            Recorder b = new Recorder("B", trail);
            publisher.subscribe(a);
            publisher.subscribe(b);
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            publisher.unsubscribe(a);
            publisher.publish(new GemSpawnedEvent("g", p(2, 2)));
            assertEquals(1, a.own.size());
            assertEquals(2, b.own.size());
            assertEquals(1, publisher.getListenerCount());
        }

        @Test
        @DisplayName("unsubscribing an unknown listener or null does nothing")
        void unsubscribeUnknown() {
            publisher.subscribe(new Recorder("A", trail));
            publisher.unsubscribe(new Recorder("Z", trail));
            publisher.unsubscribe(null);
            assertEquals(1, publisher.getListenerCount());
        }

        @Test
        @DisplayName("publish(null) is ignored and reaches nobody")
        void publishNull() {
            Recorder r = new Recorder("A", trail);
            publisher.subscribe(r);
            publisher.publish(null);
            assertTrue(r.own.isEmpty());
        }

        @Test
        @DisplayName("a listener can unsubscribe itself while being called without disturbing the others")
        void selfUnsubscribeDuringDispatch() {
            Recorder after = new Recorder("after", trail);
            GameEventListener once = new GameEventListener() {
                @Override
                public void onEvent(GameEvent event) {
                    trail.add("once:" + event.getType());
                    publisher.unsubscribe(this);
                }
            };
            publisher.subscribe(once);
            publisher.subscribe(after);
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            publisher.publish(new GemSpawnedEvent("g", p(2, 2)));
            assertEquals(List.of("once:GemSpawned", "after:GemSpawned", "after:GemSpawned"), trail);
            assertEquals(1, publisher.getListenerCount());
        }

        @Test
        @DisplayName("a listener added during dispatch starts with the next event, not the current one")
        void subscribeDuringDispatch() {
            Recorder late = new Recorder("late", trail);
            GameEventListener adder = new GameEventListener() {
                private boolean done;

                @Override
                public void onEvent(GameEvent event) {
                    trail.add("adder:" + event.getType());
                    if (!done) {
                        done = true;
                        publisher.subscribe(late);
                    }
                }
            };
            publisher.subscribe(adder);
            publisher.publish(new GemSpawnedEvent("g", p(1, 1)));
            publisher.publish(new GemSpawnedEvent("g", p(2, 2)));
            assertEquals(List.of("adder:GemSpawned", "adder:GemSpawned", "late:GemSpawned"), trail);
        }

        @Test
        @DisplayName("a listener may be any lambda, which is how the engine's observers are wired")
        void lambdaListener() {
            List<String> seen = new ArrayList<>();
            publisher.subscribe(e -> seen.add(e.getGameId() + "/" + e.getType()));
            publisher.publish(new GemSpawnedEvent("game-7", p(1, 1)));
            assertEquals(List.of("game-7/GemSpawned"), seen);
        }
    }

    // ================================================================== event header and the nine v1 events

    @Nested
    @DisplayName("event header and the original nine events")
    class CoreEvents {

        @Test
        @DisplayName("every event carries its game id, a type name and a creation timestamp")
        void header() {
            GameEvent e = new GemSpawnedEvent("game-1", p(1, 1));
            assertEquals("game-1", e.getGameId());
            assertEquals("GemSpawned", e.getType());
            assertTrue(e.getTimestamp() > 0);
        }

        @Test
        @DisplayName("each original event is delivered with its documented type name and an empty payload")
        void typeNamesAndEmptyPayloads() {
            List<GameEvent> events = List.of(
                new GameStartedEvent("g", "EASY", p(1, 1), 3, 135.0, "SE"),
                new HeroMovedEvent("g", p(1, 1), p(2, 1), Direction.RIGHT, 90.0, "E"),
                new LifeLostEvent("g", 2, "WELL", p(1, 1), 135.0, "SE"),
                new GemCollectedEvent("g", p(3, 3), 4, 1),
                new TeleportedEvent("g", p(3, 3), p(6, 6), 135.0, "SE"),
                new EnemyMovedEvent("g", "e1", p(4, 4), p(4, 5)),
                new GemSpawnedEvent("g", p(5, 5)),
                new TurnCompletedEvent("g", 7, GameStatus.IN_PROGRESS, 90.0, "E"),
                new GameEndedEvent("g", GameStatus.WON, new Score(2, 14, 3, 1500L)));
            List<String> expected = List.of("GameStarted", "HeroMoved", "LifeLost", "GemCollected",
                "TeleportedThroughLoophole", "EnemyMoved", "GemSpawned", "TurnCompleted", "GameEnded");

            List<GameEvent> received = new ArrayList<>();
            publisher.subscribe(received::add);
            events.forEach(publisher::publish);

            assertEquals(9, received.size());
            for (int i = 0; i < 9; i++) {
                assertSame(events.get(i), received.get(i));
                assertEquals(expected.get(i), received.get(i).getType());
                assertTrue(received.get(i).payload().isEmpty(), expected.get(i) + " keeps the v1 mapping");
            }
        }
    }

    // ================================================================== v2 payload keys (section 14.4)

    @Nested
    @DisplayName("DEPTHS event payloads")
    class Payloads {

        private Hero richHero() {
            Hero h = new Hero(p(1, 1), 3, 5);
            h.setFacing(Direction.LEFT);
            h.addSoul(4, CFG.soulMax());
            h.addRift(2, CFG.riftMax());
            h.setPickaxeCharges(1);
            h.setDashCooldown(2);
            h.setParryCooldown(1);
            h.addEffect(Effects.LAMP_GUTTER, 3);
            h.addEffect(Effects.SUN_BLESSED, 2);
            return h;
        }

        @Test
        @DisplayName("HeroStatus: ten keys in order, values from the hero and the config, no lives field")
        void heroStatusPayload() {
            HeroStatusEvent e = new HeroStatusEvent("g", richHero(), CFG);
            assertEquals("HeroStatus", e.getType());
            assertEquals(List.of("soul", "maxSoul", "riftCharges", "riftMax", "lampRadius",
                                 "pickaxeCharges", "dashCooldown", "parryCooldown",
                                 "specialCooldown", "characterId", "facing", "effects"), keys(e));
            Map<String, Object> m = e.payload();
            assertEquals(4, m.get("soul"));
            assertEquals(CFG.soulMax(), m.get("maxSoul"));
            assertEquals(2, m.get("riftCharges"));
            assertEquals(CFG.riftMax(), m.get("riftMax"));
            assertEquals(CFG.gutterRadius(), m.get("lampRadius"), "the lamp is guttering");
            assertEquals(1, m.get("pickaxeCharges"));
            assertEquals(2, m.get("dashCooldown"));
            assertEquals(1, m.get("parryCooldown"));
            assertEquals("LEFT", m.get("facing"));
            assertEquals("[{id=LAMP_GUTTER, turnsLeft=3}, {id=SUN_BLESSED, turnsLeft=2}]", m.get("effects").toString());
            assertFalse(m.containsKey("lives"), "lives travel on LifeLost, GemCollected and Focused");
        }

        @Test
        @DisplayName("HeroStatus is a snapshot: later changes to the hero do not alter an event already built")
        void heroStatusIsASnapshot() {
            Hero h = richHero();
            HeroStatusEvent e = new HeroStatusEvent("g", h, CFG);
            String before = e.payload().toString();
            h.addSoul(2, CFG.soulMax());
            h.setFacing(Direction.UP);
            h.addEffect("EXTRA", 5);
            h.tickEffectsAndCooldowns();
            assertEquals(before, e.payload().toString());
            assertEquals(4, e.getSoul());
            assertEquals("LEFT", e.getFacing());
            assertEquals(2, e.getEffects().size());
        }

        @Test
        @DisplayName("HeroStatus of a fresh hero: zeros, facing RIGHT, no effects, normal lamp")
        void heroStatusFreshHero() {
            Map<String, Object> m = new HeroStatusEvent("g", new Hero(p(1, 1), 3, 5), CFG).payload();
            assertEquals(0, m.get("soul"));
            assertEquals("RIGHT", m.get("facing"));
            assertEquals(CFG.lampRadius(), m.get("lampRadius"));
            assertEquals("[]", m.get("effects").toString());
        }

        @Test
        @DisplayName("Dashed: from, to, over, slain, with positions as {x, y} maps")
        void dashedPayload() {
            DashedEvent e = new DashedEvent("g", p(1, 1), p(3, 1), p(2, 1), List.of("e1", "e2"));
            assertEquals("Dashed", e.getType());
            assertEquals(List.of("from", "to", "over", "slain"), keys(e));
            Map<String, Object> m = e.payload();
            assertEquals("{x=1, y=1}", m.get("from").toString());
            assertEquals("{x=3, y=1}", m.get("to").toString());
            assertEquals("{x=2, y=1}", m.get("over").toString());
            assertEquals(List.of("e1", "e2"), m.get("slain"));
        }

        @Test
        @DisplayName("Dashed copies its slain list, so the event cannot be changed from outside")
        void dashedIsImmutable() {
            List<String> slain = new ArrayList<>(List.of("e1"));
            DashedEvent e = new DashedEvent("g", p(1, 1), p(3, 1), p(2, 1), slain);
            slain.add("e2");
            assertEquals(List.of("e1"), e.getSlain());
            assertThrows(UnsupportedOperationException.class, () -> e.getSlain().add("x"));
        }

        @Test
        @DisplayName("Dashed with nothing slain still has the slain key, as an empty list")
        void dashedEmptySlain() {
            assertEquals(List.of(), new DashedEvent("g", p(1, 1), p(3, 1), p(2, 1), List.of()).payload().get("slain"));
        }

        @Test
        @DisplayName("Focused: lives and soul only")
        void focusedPayload() {
            FocusedEvent e = new FocusedEvent("g", 4, 0);
            assertEquals("Focused", e.getType());
            assertEquals(List.of("lives", "soul"), keys(e));
            assertEquals("{lives=4, soul=0}", e.payload().toString());
        }

        @Test
        @DisplayName("Struck on an enemy carries enemyId as the fourth key")
        void struckWithEnemy() {
            StruckEvent e = new StruckEvent("g", p(1, 1), p(2, 1), "ENEMY", "e1", List.of());
            assertEquals("Struck", e.getType());
            assertEquals(List.of("from", "target", "result", "enemyId"), keys(e));
            assertEquals("e1", e.payload().get("enemyId"));
            assertEquals("ENEMY", e.payload().get("result"));
        }

        @Test
        @DisplayName("Struck lists the enemies it knocked back under pushed, and leaves the key out when none moved")
        void struckWithPushed() {
            StruckEvent e = new StruckEvent("g", p(1, 1), p(2, 1), "ENEMY", "e1",
                                            List.of(new Shove("e2", p(3, 1), p(4, 1)), new Shove("e1", p(2, 1), p(3, 1))));
            assertEquals(List.of("from", "target", "result", "enemyId", "pushed"), keys(e));
            assertEquals("[{enemyId=e2, from={x=3, y=1}, to={x=4, y=1}}, {enemyId=e1, from={x=2, y=1}, to={x=3, y=1}}]",
                         e.payload().get("pushed").toString());
        }

        @Test
        @DisplayName("Struck with no enemy leaves the enemyId key out entirely")
        void struckWithoutEnemy() {
            StruckEvent e = new StruckEvent("g", p(1, 1), p(2, 1), "WHIFF", null, List.of());
            assertEquals(List.of("from", "target", "result"), keys(e));
            assertEquals("{x=2, y=1}", e.payload().get("target").toString());
        }

        @Test
        @DisplayName("RiftFired carries the origin and one entry per bolt")
        void riftFired() {
            RiftFiredEvent e = new RiftFiredEvent("g", p(1, 1), List.of(
                Bolt.banished(Direction.RIGHT, List.of(p(2, 1), p(3, 1)), p(3, 1), "e1", p(6, 6)),
                Bolt.fizzled(Direction.UP, List.of(), p(1, 1))));
            assertEquals("RiftFired", e.getType());
            assertEquals(List.of("from", "bolts"), keys(e));
            assertEquals("{x=1, y=1}", e.payload().get("from").toString());
            assertEquals(2, ((List<?>) e.payload().get("bolts")).size());
        }

        @Test
        @DisplayName("a bolt that banished an enemy carries direction, path, impact, result, enemyId and dest")
        @SuppressWarnings("unchecked")
        void riftBoltBanished() {
            Bolt b = Bolt.banished(Direction.RIGHT, List.of(p(2, 1), p(3, 1)), p(3, 1), "e1", p(6, 6));
            RiftFiredEvent e = new RiftFiredEvent("g", p(1, 1), List.of(b));
            Map<String, Object> m = ((List<Map<String, Object>>) e.payload().get("bolts")).get(0);
            assertEquals(List.of("direction", "path", "impact", "result", "enemyId", "dest"), List.copyOf(m.keySet()));
            assertEquals("RIGHT", m.get("direction"));
            assertEquals("[{x=2, y=1}, {x=3, y=1}]", m.get("path").toString());
            assertEquals("{x=3, y=1}", m.get("impact").toString());
            assertEquals("BANISHED", m.get("result"));
            assertEquals("e1", m.get("enemyId"));
            assertEquals("{x=6, y=6}", m.get("dest").toString());
        }

        @Test
        @DisplayName("a bolt that missed has only direction, path, impact and result")
        @SuppressWarnings("unchecked")
        void riftBoltFizzle() {
            RiftFiredEvent e = new RiftFiredEvent("g", p(1, 1), List.of(Bolt.fizzled(Direction.DOWN, List.of(p(1, 2)), p(1, 2))));
            Map<String, Object> m = ((List<Map<String, Object>>) e.payload().get("bolts")).get(0);
            assertEquals(List.of("direction", "path", "impact", "result"), List.copyOf(m.keySet()));
            assertEquals("FIZZLE", m.get("result"));
        }

        @Test
        @DisplayName("a bolt into a wall: empty path, impact is the hero's own cell")
        @SuppressWarnings("unchecked")
        void riftBoltIntoWall() {
            RiftFiredEvent e = new RiftFiredEvent("g", p(1, 1), List.of(Bolt.fizzled(Direction.UP, List.of(), p(1, 1))));
            Map<String, Object> m = ((List<Map<String, Object>>) e.payload().get("bolts")).get(0);
            assertEquals("[]", m.get("path").toString());
            assertEquals("{x=1, y=1}", m.get("impact").toString());
        }

        @Test
        @DisplayName("RiftFired and its bolts copy the lists they are given")
        void riftListsAreCopied() {
            List<Position> path = new ArrayList<>(List.of(p(2, 1)));
            Bolt b = Bolt.fizzled(Direction.RIGHT, path, p(2, 1));
            path.add(p(3, 1));
            assertEquals(1, b.path().size());
            List<Bolt> bolts = new ArrayList<>(List.of(b));
            RiftFiredEvent e = new RiftFiredEvent("g", p(1, 1), bolts);
            bolts.clear();
            assertEquals(1, e.getBolts().size());
        }

        @Test
        @DisplayName("the other DEPTHS events use the documented keys")
        void remainingDepthsEvents() {
            assertEquals(List.of("pos", "chargesLeft"), keys(new WallBrokenEvent("g", p(2, 2), 1)));
            assertEquals(List.of("pos"), keys(new RubbleClearedEvent("g", p(4, 3))));
            assertTrue(new ParryStanceEvent("g").payload().isEmpty());
            assertEquals(List.of("enemyId", "pos", "facing", "turns"),
                         keys(new ParriedEvent("g", "e1", p(3, 3), Direction.DOWN, 2)));
            assertEquals(List.of("enemyId", "pos"), keys(new EnemySlainEvent("g", "e1", p(3, 3))));
            assertEquals(List.of("enemyId", "pos"), keys(new EnemyRespawnedEvent("g", "e1", p(3, 3))));
            assertEquals(List.of("charges", "max", "gemPos"), keys(new ArtifactChargedEvent("g", 1, 3, p(4, 4))));
            assertEquals(List.of("kind", "pos"), keys(new PickupSpawnedEvent("g", "ANKH", p(4, 4))));
            assertEquals(List.of("kind", "pos", "pickaxeCharges"), keys(new PickupCollectedEvent("g", "PICKAXE", p(4, 4), 3)));
            assertEquals(List.of("id", "turns"), keys(new EffectAppliedEvent("g", "SUN_BLESSED", 6)));
            assertEquals(List.of("id"), keys(new EffectExpiredEvent("g", "SUN_BLESSED")));
            assertEquals(List.of("cells", "turnsLeft"), keys(new CaveInWarnedEvent("g", List.of(p(2, 2)), 2)));
            assertEquals(List.of("cells", "rubble", "crushedHero", "dust"),
                         keys(new CaveInStruckEvent("g", List.of(p(2, 2)), List.of(p(2, 2)), false, true)));
        }

        @Test
        @DisplayName("DEPTHS events travel through the publisher like any other event, payload intact")
        void payloadSurvivesPublishing() {
            List<GameEvent> received = new ArrayList<>();
            publisher.subscribe(received::add);
            publisher.publish(new HeroStatusEvent("g", richHero(), CFG));
            publisher.publish(new DashedEvent("g", p(1, 1), p(3, 1), p(2, 1), List.of()));
            publisher.publish(new FocusedEvent("g", 4, 0));
            publisher.publish(new StruckEvent("g", p(1, 1), p(2, 1), "WHIFF", null, List.of()));
            publisher.publish(new RiftFiredEvent("g", p(1, 1), List.of()));
            assertEquals(List.of("HeroStatus", "Dashed", "Focused", "Struck", "RiftFired"),
                         received.stream().map(GameEvent::getType).toList());
            for (GameEvent e : received) {
                assertNotNull(e.payload());
                assertFalse(e.payload().isEmpty() && !e.getType().equals("ParryStance"));
            }
        }
    }
}
