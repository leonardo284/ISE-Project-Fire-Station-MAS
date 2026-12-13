package env;

import env.model.Direction;
import env.model.FireStationModelImpl;
import env.model.Orientation;
import env.model.Vector2D;
import org.junit.Test;

import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class FireStationModelImplTest {

    /** Verifies water consumption, station-only refilling, and failed refills elsewhere. */
    @Test
    public void waterIsConsumedForExtinguishingAndCanOnlyBeRefilledAtStation() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        model.setAgentPose("firefighter", Vector2D.of(0, 1), Orientation.NORTH);
        assertEquals(FireStationModelImpl.WATER_CAPACITY, model.getWaterLevel("firefighter"));

        for (int x = 1; x <= 4; x++) {
            Vector2D fire = Vector2D.of(x, 1);
            assertTrue(model.addFire(fire));
            assertTrue(model.setAgentPose("firefighter", fire, Orientation.NORTH));
            assertTrue(model.extinguishFire("firefighter"));
        }

        assertEquals(0, model.getWaterLevel("firefighter"));
        Vector2D nextFire = Vector2D.of(5, 1);
        assertTrue(model.addFire(nextFire));
        assertTrue(model.setAgentPose("firefighter", nextFire, Orientation.NORTH));
        assertFalse(model.extinguishFire("firefighter"));
        assertFalse(model.refillWater("firefighter"));
        assertTrue(model.getFires().contains(nextFire));

        assertTrue(model.setAgentPose("firefighter", Vector2D.of(0, 1), Orientation.NORTH));
        assertTrue(model.refillWater("firefighter"));
        assertEquals(FireStationModelImpl.WATER_CAPACITY, model.getWaterLevel("firefighter"));
    }

    /** Verifies fire assignment prefers station proximity and skips reservations. */
    @Test
    public void unreservedFireSelectionPrioritizesNearStationAndSkipsReservedFires() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D first = Vector2D.of(1, 0);
        Vector2D second = Vector2D.of(2, 0);
        Vector2D farther = Vector2D.of(5, 5);
        assertTrue(model.addFire(first));
        assertTrue(model.addFire(second));
        assertTrue(model.addFire(farther));

        assertEquals(first, model.getHighestPriorityUnreservedFire().orElseThrow());
        assertTrue(model.reserveFire(first));
        assertEquals(second, model.getHighestPriorityUnreservedFire().orElseThrow());
        assertTrue(model.releaseFire(first));
        assertTrue(model.releaseFire(first));
        assertEquals(first, model.getHighestPriorityUnreservedFire().orElseThrow());
    }

    /** Verifies dispatch scoring accounts for fire age, distance, and water. */
    @Test
    public void dispatchScoreUsesFireAgeDistanceAndWaterAvailability() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        model.setAgentPose("firefighter", Vector2D.of(0, 1), Orientation.NORTH);
        model.setAgentPose("firefighter2", Vector2D.of(2, 1), Orientation.NORTH);

        for (int x = 1; x <= 4; x++) {
            Vector2D trainingFire = Vector2D.of(x, 3);
            assertTrue(model.addFire(trainingFire));
            assertTrue(model.setAgentPose("firefighter", trainingFire, Orientation.NORTH));
            assertTrue(model.extinguishFire("firefighter"));
        }
        assertTrue(model.setAgentPose("firefighter", Vector2D.of(0, 1), Orientation.NORTH));

        Vector2D targetFire = Vector2D.of(2, 2);
        assertTrue(model.addFire(targetFire));
        double priorityBeforeScoring = model.getFirePriority(targetFire);
        double lowWaterScore = model.getFireDispatchScore("firefighter", targetFire);
        double fullWaterScore = model.getFireDispatchScore("firefighter2", targetFire);
        double priorityAfterScoring = model.getFirePriority(targetFire);

        assertTrue(priorityBeforeScoring >= 1.0);
        assertTrue(lowWaterScore * (Math.sqrt(5.0) + 1.0) + 1e-9 >= 0.5 * priorityBeforeScoring);
        assertTrue(lowWaterScore * (Math.sqrt(5.0) + 1.0) - 1e-9 <= 0.5 * priorityAfterScoring);
        assertTrue(fullWaterScore * 2.0 + 1e-9 >= priorityBeforeScoring);
        assertTrue(fullWaterScore * 2.0 - 1e-9 <= priorityAfterScoring);
    }

    /** Verifies Jason can parse both firefighter and dispatcher agents. */
    @Test
    public void firefighterAndDispatcherPlansParse() throws Exception {
        jason.asSemantics.Agent firefighter = new jason.asSemantics.Agent();
        firefighter.initAg();
        firefighter.parseAS(new File("src/main/asl/firefighter.asl"));
        assertNotNull(firefighter.getIA(".plan_fire"));

        jason.asSemantics.Agent dispatcher = new jason.asSemantics.Agent();
        dispatcher.initAg();
        dispatcher.parseAS(new File("src/main/asl/dispatcher.asl"));

        jason.asSemantics.Agent civilian = new jason.asSemantics.Agent();
        civilian.initAg();
        civilian.parseAS(new File("src/main/asl/civilian.asl"));
    }

    /** Verifies invalid, occupied, duplicate, and station fire positions are rejected. */
    @Test
    public void addFireRejectsStationOccupiedOutOfGridDuplicateAndNullPositions() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        for (int y = 0; y <= 2; y++) {
            assertFalse(model.addFire(Vector2D.of(0, y)));
        }
        assertTrue(model.setAgentPose("civilian", 4, 4, Orientation.NORTH));
        assertFalse(model.addFire(Vector2D.of(4, 4)));
        assertFalse(model.addFire(Vector2D.of(8, 4)));

        Vector2D fire = Vector2D.of(5, 5);
        assertTrue(model.addFire(fire));
        assertFalse(model.addFire(fire));
        assertFalse(model.addFire(null));
    }

    /** Verifies that a fire can be reserved by only one caller. */
    @Test
    public void reserveFireIsExclusiveAndRejectsMissingFire() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D fire = Vector2D.of(4, 4);
        assertTrue(model.addFire(fire));

        assertTrue(model.reserveFire(fire));
        assertFalse(model.reserveFire(fire));
        assertFalse(model.reserveFire(Vector2D.of(5, 5)));
    }

    /** Verifies removal clears a fire's metadata and extinguishing removes it. */
    @Test
    public void removeFireClearsReservationAndNumberAndExtinguishingRemovesFire() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D reservedFire = Vector2D.of(3, 3);
        assertTrue(model.addFire(reservedFire));
        int fireNumber = model.getFireNumber(reservedFire);
        assertTrue(model.reserveFire(reservedFire));

        assertTrue(model.removeFire(reservedFire));
        assertFalse(model.getFires().contains(reservedFire));
        assertFalse(model.getUnreservedFires().contains(reservedFire));
        try {
            model.getFireNumber(reservedFire);
            throw new AssertionError("Removed fire must no longer have a number");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("No fire"));
        }

        Vector2D extinguishable = Vector2D.of(5, 5);
        assertTrue(model.addFire(extinguishable));
        assertTrue(model.getFireNumber(extinguishable) > fireNumber);
        assertTrue(model.setAgentPose("firefighter", extinguishable, Orientation.NORTH));
        assertTrue(model.extinguishFire("firefighter"));
        assertFalse(model.getFires().contains(extinguishable));
    }

    /** Verifies extinguishing requires the agent to be on the fire with sufficient water. */
    @Test
    public void extinguishFailsAwayFromFireAndConsumesExactlyTheCostWhenOnFire() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D position = Vector2D.of(4, 4);
        assertTrue(model.setAgentPose("firefighter", 3, 3, Orientation.NORTH));
        assertFalse(model.extinguishFire("firefighter"));

        assertTrue(model.addFire(position));
        assertTrue(model.setAgentPose("firefighter", position, Orientation.NORTH));

        int waterBefore = model.getWaterLevel("firefighter");
        assertTrue(model.extinguishFire("firefighter"));
        assertEquals(waterBefore - FireStationModelImpl.WATER_PER_EXTINGUISH,
                model.getWaterLevel("firefighter"));
    }

    /** Verifies each station cell accepts refills and other cells do not. */
    @Test
    public void refillWorksAtEachStationCellAndFailsOutside() {
        FireStationModelImpl model = new FireStationModelImpl(6, 6);
        assertTrue(model.setAgentPose("firefighter", 5, 5, Orientation.NORTH));
        for (int y = 0; y <= 2; y++) {
            emptyTankWithFourFires(model, y);
            assertEquals(0, model.getWaterLevel("firefighter"));
            assertTrue(model.setAgentPose("firefighter", 0, y, Orientation.NORTH));
            assertTrue(model.refillWater("firefighter"));
            assertEquals(FireStationModelImpl.WATER_CAPACITY, model.getWaterLevel("firefighter"));
        }

        assertTrue(model.setAgentPose("firefighter", 5, 5, Orientation.NORTH));
        int waterBefore = model.getWaterLevel("firefighter");
        assertFalse(model.refillWater("firefighter"));
        assertEquals(waterBefore, model.getWaterLevel("firefighter"));
    }

    /** Places four fires while leaving the supplied station row clear. */
    private static void emptyTankWithFourFires(FireStationModelImpl model, int stationRow) {
        int fireY = stationRow + 3;
        for (int x = 1; x <= 4; x++) {
            Vector2D fire = Vector2D.of(x, fireY);
            assertTrue(model.addFire(fire));
            assertTrue(model.setAgentPose("firefighter", fire, Orientation.NORTH));
            assertTrue(model.extinguishFire("firefighter"));
        }
    }

    /** Verifies civilians cannot enter restricted cells while firefighters can enter fires. */
    @Test
    public void civiliansCannotEnterFireOrStationButFirefightersCanEnterFire() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D fire = Vector2D.of(5, 5);
        assertTrue(model.addFire(fire));
        assertTrue(model.setAgentPose("civilianOne", 4, 4, Orientation.NORTH));
        assertFalse(model.setAgentPose("civilianOne", fire, Orientation.NORTH));
        assertFalse(model.setAgentPose("civilianOne", 0, 0, Orientation.NORTH));

        assertTrue(model.setAgentPose("firefighter", 0, 1, Orientation.NORTH));
        assertTrue(model.setAgentPose("firefighter", fire, Orientation.NORTH));
    }

    /** Verifies station slots are assigned according to each agent's role and name. */
    @Test
    public void stationPositionsAreMappedByAgentRole() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);

        assertEquals(Vector2D.of(0, 0), model.getStationPosition("dispatcher"));
        assertEquals(Vector2D.of(0, 1), model.getStationPosition("firefighter"));
        assertEquals(Vector2D.of(0, 2), model.getStationPosition("firefighter2"));
        try {
            model.getStationPosition("unknown");
            throw new AssertionError("Unknown agent should not have a station slot");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("No station slot"));
        }
    }

    /** Verifies civilian spawn locations avoid stations, fires, and other agents. */
    @Test
    public void randomCivilianPositionsAvoidStationFiresAndAgents() {
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D agentPosition = Vector2D.of(5, 5);
        Vector2D fire = Vector2D.of(5, 4);
        assertTrue(model.setAgentPose("firefighter", 0, 1, Orientation.NORTH));
        assertTrue(model.setAgentPose("civilianExisting", agentPosition, Orientation.NORTH));
        assertTrue(model.addFire(fire));

        for (int i = 0; i < 100; i++) {
            Vector2D position = model.getRandomCivilianPosition();
            assertFalse(model.isStationPosition(position));
            assertFalse(model.getFires().contains(position));
            assertFalse(model.getAgentByPosition(position).isPresent());
        }
    }

    /** Verifies nearer firefighters score higher and new fires start at base priority. */
    @Test
    public void closerFirefighterHasHigherDispatchScoreAndPriorityStartsAtOne() {
        FireStationModelImpl model = new FireStationModelImpl(10, 10);
        assertTrue(model.setAgentPose("firefighter", 1, 1, Orientation.NORTH));
        assertTrue(model.setAgentPose("firefighter2", 8, 8, Orientation.NORTH));
        Vector2D fire = Vector2D.of(2, 1);
        assertTrue(model.addFire(fire));

        assertTrue(model.getFirePriority(fire) >= 1.0);
        assertTrue(model.getFireDispatchScore("firefighter", fire)
                > model.getFireDispatchScore("firefighter2", fire));
    }

    /** Verifies nearest-fire selection ignores reserved fires. */
    @Test
    public void nearestUnreservedFireSkipsReservedFire() {
        FireStationModelImpl model = new FireStationModelImpl(10, 10);
        assertTrue(model.setAgentPose("firefighter", 0, 1, Orientation.NORTH));
        Vector2D nearest = Vector2D.of(1, 1);
        Vector2D nextNearest = Vector2D.of(4, 4);
        assertTrue(model.addFire(nearest));
        assertTrue(model.addFire(nextNearest));
        assertEquals(nearest, model.getNearestUnreservedFire("firefighter").orElseThrow());
        assertTrue(model.reserveFire(nearest));

        assertEquals(nextNearest, model.getNearestUnreservedFire("firefighter").orElseThrow());
    }

    /** Verifies concurrent attempts to reserve one fire have exactly one winner. */
    @Test
    public void concurrentReservationsAllowExactlyOneWinnerAcrossFiftyRaces() throws Exception {
        final int threadCount = 8;
        FireStationModelImpl model = new FireStationModelImpl(8, 8);
        Vector2D fire = Vector2D.of(4, 4);
        assertTrue(model.addFire(fire));

        for (int iteration = 0; iteration < 50; iteration++) {
            CountDownLatch ready = new CountDownLatch(threadCount);
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch finished = new CountDownLatch(threadCount);
            AtomicInteger winners = new AtomicInteger();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            for (int thread = 0; thread < threadCount; thread++) {
                new Thread(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        if (model.reserveFire(fire)) {
                            winners.incrementAndGet();
                        }
                    } catch (Throwable error) {
                        failure.compareAndSet(null, error);
                    } finally {
                        finished.countDown();
                    }
                }).start();
            }

            assertTrue("Reservation threads did not become ready", ready.await(3, TimeUnit.SECONDS));
            start.countDown();
            assertTrue("Reservation threads did not finish", finished.await(3, TimeUnit.SECONDS));
            if (failure.get() != null) {
                throw new AssertionError("Reservation thread failed", failure.get());
            }
            assertEquals(1, winners.get());
            assertTrue(model.releaseFire(fire));
        }
    }
}
