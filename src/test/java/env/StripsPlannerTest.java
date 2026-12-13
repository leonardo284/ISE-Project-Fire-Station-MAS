package env;

import env.model.StripsPlanner;
import env.model.Vector2D;
import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StripsPlannerTest {

    private final StripsPlanner planner = new StripsPlanner();

    /** Verifies that sufficient water yields direct moves followed by extinguishing. */
    @Test
    public void sufficientWaterProducesDirectMoveAndExtinguishPlan() {
        List<StripsPlanner.Action> plan = planner.plan(
                        0, 0, 25, 3, 3, 0, 0, 5, 5, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertFalse(plan.stream().anyMatch(action -> action instanceof StripsPlanner.Refill));
        assertTrue(plan.get(plan.size() - 1) instanceof StripsPlanner.Extinguish);
    }

    /** Verifies that a refill is planned before extinguishing when needed. */
    @Test
    public void insufficientWaterPlansRefillBeforeExtinguishing() {
        int baseX = 0;
        int baseY = 0;
        int fireX = 5;
        int fireY = 4;
        List<StripsPlanner.Action> plan = planner.plan(
                        4, 4, 0, fireX, fireY, baseX, baseY, 8, 8, 100, 25,
                        Collections.emptySet())
                .orElseThrow(AssertionError::new);

        int x = 4;
        int y = 4;
        int water = 0;
        boolean refilled = false;
        boolean extinguished = false;
        for (StripsPlanner.Action action : plan) {
            if (action instanceof StripsPlanner.Move) {
                StripsPlanner.Move move = (StripsPlanner.Move) action;
                assertEquals(x, move.getFromX());
                assertEquals(y, move.getFromY());
                x = move.getToX();
                y = move.getToY();
            } else if (action instanceof StripsPlanner.Refill) {
                assertEquals(baseX, x);
                assertEquals(baseY, y);
                water = 100;
                refilled = true;
            } else if (action instanceof StripsPlanner.Extinguish) {
                assertEquals(fireX, x);
                assertEquals(fireY, y);
                assertTrue(water >= 25);
                extinguished = true;
            }
        }

        assertTrue(refilled);
        assertTrue(extinguished);
    }

    /** Verifies that a blocked route to the fire produces no plan. */
    @Test
    public void plannerReturnsEmptyWhenFireCellCannotBeReached() {
        Set<Vector2D> blocked = new HashSet<>();
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                if (!(x == 0 && y == 0) && !(x == 2 && y == 2)) {
                    blocked.add(Vector2D.of(x, y));
                }
            }
        }
        Optional<List<StripsPlanner.Action>> plan = planner.plan(
                0, 0, 100, 2, 2, 0, 0, 3, 3, 100, 25, blocked);

        assertFalse(plan.isPresent());
    }

    /** Verifies that the planner routes around other fire cells. */
    @Test
    public void plannerRoutesAroundOtherFireCells() {
        Vector2D otherFire = Vector2D.of(1, 0);
        List<StripsPlanner.Action> plan = planner.plan(
                        0, 0, 100, 2, 0, 0, 1, 3, 2, 100, 25,
                        Collections.singleton(otherFire))
                .orElseThrow(AssertionError::new);

        assertFalse(plan.stream()
                .filter(action -> action instanceof StripsPlanner.Move)
                .map(action -> (StripsPlanner.Move) action)
                .anyMatch(move -> move.getToX() == otherFire.getX()
                        && move.getToY() == otherFire.getY()));
    }

    /** Verifies that a firefighter already at the fire only needs to extinguish it. */
    @Test
    public void fireUnderfootProducesOnlyExtinguish() {
        List<StripsPlanner.Action> plan = planner.plan(
                        2, 2, 25, 2, 2, 0, 0, 5, 5, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertEquals(1, plan.size());
        assertTrue(plan.get(0) instanceof StripsPlanner.Extinguish);
    }

    /** Verifies that an unobstructed route uses Chebyshev-distance movement steps. */
    @Test
    public void unobstructedMoveCountUsesChebyshevDistance() {
        int startX = 0;
        int startY = 1;
        int fireX = 5;
        int fireY = 3;
        int distance = Math.max(Math.abs(fireX - startX), Math.abs(fireY - startY));
        List<StripsPlanner.Action> plan = planner.plan(
                        startX, startY, 100, fireX, fireY, 0, 0, 7, 6, 100, 25,
                        Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertEquals(distance, countMoves(plan));
        assertEquals(distance + 1, plan.size());
    }

    /** Verifies that water exactly equal to the extinguishing cost is sufficient. */
    @Test
    public void waterEqualToCostDoesNotRequireRefill() {
        List<StripsPlanner.Action> plan = planner.plan(
                        1, 1, 25, 4, 4, 0, 0, 6, 6, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertFalse(containsRefill(plan));
    }

    /** Verifies that water below the extinguishing cost requires a refill. */
    @Test
    public void waterBelowCostRequiresRefill() {
        List<StripsPlanner.Action> plan = planner.plan(
                        1, 1, 24, 4, 4, 0, 0, 6, 6, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertTrue(containsRefill(plan));
    }

    /** Verifies that a firefighter at base refills before leaving with low water. */
    @Test
    public void firefighterAtBaseRefillsBeforeLeavingWhenWaterIsLow() {
        List<StripsPlanner.Action> plan = planner.plan(
                        0, 0, 0, 3, 3, 0, 0, 5, 5, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);

        assertTrue(plan.get(0) instanceof StripsPlanner.Refill);
    }

    /** Verifies refill location and continuity of movement after refilling. */
    @Test
    public void refillIsOnlyAtBaseAndMovesContinueFromPreviousDestination() {
        int baseX = 0;
        int baseY = 0;
        int x = 2;
        int y = 2;
        List<StripsPlanner.Action> plan = planner.plan(
                        x, y, 0, 5, 5, baseX, baseY, 7, 7, 100, 25, Collections.emptySet())
                .orElseThrow(AssertionError::new);
        boolean sawRefill = false;

        for (StripsPlanner.Action action : plan) {
            if (action instanceof StripsPlanner.Move) {
                StripsPlanner.Move move = (StripsPlanner.Move) action;
                assertEquals(x, move.getFromX());
                assertEquals(y, move.getFromY());
                x = move.getToX();
                y = move.getToY();
            } else if (action instanceof StripsPlanner.Refill) {
                assertEquals(baseX, x);
                assertEquals(baseY, y);
                sawRefill = true;
            }
        }

        assertTrue(sawRefill);
    }

    /** Verifies blocked cells are avoided while start and target occupancy are ignored. */
    @Test
    public void blockedCellsAreAvoidedButStartAndFireOccupancyAreIgnored() {
        Vector2D start = Vector2D.of(0, 0);
        Vector2D fire = Vector2D.of(3, 3);
        Vector2D blocked = Vector2D.of(1, 0);
        Set<Vector2D> occupied = new HashSet<>();
        occupied.add(start);
        occupied.add(fire);
        occupied.add(blocked);
        List<StripsPlanner.Action> plan = planner.plan(
                        0, 0, 100, 3, 3, 0, 0, 4, 4, 100, 25, occupied)
                .orElseThrow(AssertionError::new);

        assertFalse(plan.stream()
                .filter(action -> action instanceof StripsPlanner.Move)
                .map(action -> (StripsPlanner.Move) action)
                .anyMatch(move -> move.getToX() == blocked.getX()
                        && move.getToY() == blocked.getY()));
    }

    /** Verifies every planned move stays within the grid. */
    @Test
    public void plannedMovesStayWithinGrid() {
        int width = 4;
        int height = 5;
        List<StripsPlanner.Action> plan = planner.plan(
                        0, 0, 100, 3, 4, 0, 0, width, height, 100, 25,
                        Collections.emptySet())
                .orElseThrow(AssertionError::new);

        for (StripsPlanner.Action action : plan) {
            if (action instanceof StripsPlanner.Move) {
                StripsPlanner.Move move = (StripsPlanner.Move) action;
                assertTrue(move.getToX() >= 0 && move.getToX() < width);
                assertTrue(move.getToY() >= 0 && move.getToY() < height);
            }
        }
    }

    /** Verifies an out-of-grid start is rejected. */
    @Test
    public void outOfGridStartReturnsEmpty() {
        assertFalse(planner.plan(-1, 0, 100, 1, 1, 0, 0, 3, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies an out-of-grid fire is rejected. */
    @Test
    public void outOfGridFireReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 100, 3, 1, 0, 0, 3, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies an out-of-grid base is rejected. */
    @Test
    public void outOfGridBaseReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 100, 1, 1, 3, 0, 3, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies negative water values are rejected. */
    @Test
    public void negativeWaterReturnsEmpty() {
        assertFalse(planner.plan(0, 0, -1, 1, 1, 0, 0, 3, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies water above tank capacity is rejected. */
    @Test
    public void waterAboveCapacityReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 101, 1, 1, 0, 0, 3, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies a non-positive tank capacity is rejected. */
    @Test
    public void nonPositiveCapacityReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 0, 1, 1, 0, 0, 3, 3, 0, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies a non-positive extinguishing cost is rejected. */
    @Test
    public void nonPositiveExtinguishCostReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 100, 1, 1, 0, 0, 3, 3, 100, 0,
                Collections.emptySet()).isPresent());
    }

    /** Verifies a non-positive grid width is rejected. */
    @Test
    public void nonPositiveWidthReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 100, 1, 1, 0, 0, 0, 3, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Verifies a non-positive grid height is rejected. */
    @Test
    public void nonPositiveHeightReturnsEmpty() {
        assertFalse(planner.plan(0, 0, 100, 1, 1, 0, 0, 3, 0, 100, 25,
                Collections.emptySet()).isPresent());
    }

    /** Replays plans for fixed random scenarios to check their legality. */
    @Test
    public void fixedSeedRandomPlansReplayLegally() {
        Random random = new Random(2842026L);
        int replayed = 0;
        for (int scenario = 0; scenario < 200; scenario++) {
            int width = 5 + random.nextInt(6);
            int height = 5 + random.nextInt(6);
            int startX = random.nextInt(width);
            int startY = random.nextInt(height);
            int fireX = random.nextInt(width);
            int fireY = random.nextInt(height);
            int baseX = random.nextInt(width);
            int baseY = random.nextInt(height);
            int water = random.nextInt(101);
            Set<Vector2D> occupied = new HashSet<>();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (random.nextDouble() < 0.18) {
                        occupied.add(Vector2D.of(x, y));
                    }
                }
            }

            Optional<List<StripsPlanner.Action>> planned = planner.plan(
                    startX, startY, water, fireX, fireY, baseX, baseY,
                    width, height, 100, 25, occupied);
            if (!planned.isPresent()) {
                continue;
            }
            replayPlan(planned.get(), startX, startY, water, fireX, fireY,
                    baseX, baseY, width, height, 100, 25, occupied);
            replayed++;
        }

        assertTrue("Expected at least one reachable generated scenario", replayed > 0);
    }

    /** Verifies a tank unable to hold the extinguishing cost cannot be planned. */
    @Test
    public void insufficientCapacityReturnsEmptyWithoutThrowing() {
        Optional<List<StripsPlanner.Action>> plan = planner.plan(
                1, 1, 0, 2, 2, 0, 0, 3, 3, 24, 25, Collections.emptySet());

        assertFalse(plan.isPresent());
    }

    /** Counts movement actions in a planner result. */
    private static int countMoves(List<StripsPlanner.Action> plan) {
        return (int) plan.stream().filter(action -> action instanceof StripsPlanner.Move).count();
    }

    /** Checks whether a planner result contains a refill action. */
    private static boolean containsRefill(List<StripsPlanner.Action> plan) {
        return plan.stream().anyMatch(action -> action instanceof StripsPlanner.Refill);
    }

    /** Simulates each action and asserts that the resulting plan is executable. */
    private static void replayPlan(List<StripsPlanner.Action> plan, int startX, int startY, int initialWater,
                                   int fireX, int fireY, int baseX, int baseY, int width, int height,
                                   int capacity, int cost, Set<Vector2D> occupied) {
        int x = startX;
        int y = startY;
        int water = initialWater;
        boolean firePresent = true;
        for (StripsPlanner.Action action : plan) {
            if (action instanceof StripsPlanner.Move) {
                StripsPlanner.Move move = (StripsPlanner.Move) action;
                assertEquals(x, move.getFromX());
                assertEquals(y, move.getFromY());
                assertTrue(Math.max(Math.abs(move.getToX() - x), Math.abs(move.getToY() - y)) == 1);
                assertTrue(move.getToX() >= 0 && move.getToX() < width);
                assertTrue(move.getToY() >= 0 && move.getToY() < height);
                Vector2D destination = Vector2D.of(move.getToX(), move.getToY());
                assertTrue(!occupied.contains(destination)
                        || destination.equals(Vector2D.of(startX, startY))
                        || destination.equals(Vector2D.of(fireX, fireY)));
                x = move.getToX();
                y = move.getToY();
            } else if (action instanceof StripsPlanner.Refill) {
                assertEquals(baseX, x);
                assertEquals(baseY, y);
                assertTrue(water < capacity);
                water = capacity;
            } else if (action instanceof StripsPlanner.Extinguish) {
                StripsPlanner.Extinguish extinguish = (StripsPlanner.Extinguish) action;
                assertEquals(fireX, extinguish.getX());
                assertEquals(fireY, extinguish.getY());
                assertEquals(fireX, x);
                assertEquals(fireY, y);
                assertTrue(firePresent);
                assertTrue(water >= cost);
                water -= cost;
                firePresent = false;
            } else {
                throw new AssertionError("Unknown planner action: " + action);
            }
        }
        assertFalse("Replay should extinguish the fire", firePresent);
    }
}
