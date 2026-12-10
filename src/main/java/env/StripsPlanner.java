package env;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Breadth-first STRIPS planner for moving to one fire, refilling if necessary,
 * and extinguishing it.
 */
public final class StripsPlanner {

    public interface Action {
    }

    public static final class Move implements Action {
        private final int fromX;
        private final int fromY;
        private final int toX;
        private final int toY;

        public Move(int fromX, int fromY, int toX, int toY) {
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
        }

        public int getFromX() {
            return fromX;
        }

        public int getFromY() {
            return fromY;
        }

        public int getToX() {
            return toX;
        }

        public int getToY() {
            return toY;
        }

        @Override
        public String toString() {
            return "move(" + fromX + "," + fromY + "," + toX + "," + toY + ")";
        }
    }

    public static final class Refill implements Action {
        @Override
        public String toString() {
            return "refill";
        }
    }

    public static final class Extinguish implements Action {
        private final int x;
        private final int y;

        public Extinguish(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public int getX() {
            return x;
        }

        public int getY() {
            return y;
        }

        @Override
        public String toString() {
            return "extinguish(" + x + "," + y + ")";
        }
    }

    private static final class State {
        private final int x;
        private final int y;
        private final int water;
        private final boolean firePresent;

        private State(int x, int y, int water, boolean firePresent) {
            this.x = x;
            this.y = y;
            this.water = water;
            this.firePresent = firePresent;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof State)) {
                return false;
            }
            State state = (State) other;
            return x == state.x && y == state.y && water == state.water
                    && firePresent == state.firePresent;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + water;
            result = 31 * result + (firePresent ? 1 : 0);
            return result;
        }
    }

    private static final class Problem {
        private final int fireX;
        private final int fireY;
        private final int baseX;
        private final int baseY;
        private final int width;
        private final int height;
        private final int waterCapacity;
        private final int waterPerExtinguish;
        private final Set<Vector2D> blocked;

        private Problem(int fireX, int fireY, int baseX, int baseY, int width, int height,
                        int waterCapacity, int waterPerExtinguish, Set<Vector2D> blocked) {
            this.fireX = fireX;
            this.fireY = fireY;
            this.baseX = baseX;
            this.baseY = baseY;
            this.width = width;
            this.height = height;
            this.waterCapacity = waterCapacity;
            this.waterPerExtinguish = waterPerExtinguish;
            this.blocked = blocked;
        }
    }

    private static final class SearchNode {
        private final State state;
        private final SearchNode previous;
        private final Action action;

        private SearchNode(State state, SearchNode previous, Action action) {
            this.state = state;
            this.previous = previous;
            this.action = action;
        }
    }

    private abstract static class Operator {
        private final String name;
        private final Set<String> preconditions;
        private final Set<String> addList;
        private final Set<String> deleteList;

        private Operator(String name, String[] preconditions, String[] addList, String[] deleteList) {
            this.name = name;
            this.preconditions = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(preconditions)));
            this.addList = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(addList)));
            this.deleteList = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(deleteList)));
        }

        private boolean applicable(State state, Problem problem) {
            return factsTrue(state, problem).containsAll(preconditions);
        }

        protected abstract Set<String> factsTrue(State state, Problem problem);

        private State apply(State state, Problem problem) {
            if (!applicable(state, problem)) {
                throw new IllegalStateException("Operator is not applicable: " + name);
            }
            return applyEffects(state, problem);
        }

        protected abstract State applyEffects(State state, Problem problem);

        protected abstract Action toAction(State before, State after);
    }

    /**
     * Move preconditions: destination is in bounds, adjacent and unoccupied.
     * Effects: replace the current position with the destination position.
     */
    private static final class MoveOperator extends Operator {
        private final int toX;
        private final int toY;

        private MoveOperator(int toX, int toY) {
            super("move", new String[]{"at_current", "destination_inside", "destination_unoccupied", "adjacent"},
                    new String[]{"at_destination"}, new String[]{"at_current"});
            this.toX = toX;
            this.toY = toY;
        }

        @Override
        protected Set<String> factsTrue(State state, Problem problem) {
            Set<String> facts = new HashSet<>();
            facts.add("at_current");
            int dx = Math.abs(toX - state.x);
            int dy = Math.abs(toY - state.y);
            Vector2D destination = Vector2D.of(toX, toY);
            if (inside(toX, toY, problem.width, problem.height)) {
                facts.add("destination_inside");
            }
            if (!problem.blocked.contains(destination)) {
                facts.add("destination_unoccupied");
            }
            if ((dx != 0 || dy != 0) && dx <= 1 && dy <= 1) {
                facts.add("adjacent");
            }
            return facts;
        }

        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(toX, toY, state.water, state.firePresent);
        }

        @Override
        protected Action toAction(State before, State after) {
            return new Move(before.x, before.y, after.x, after.y);
        }
    }

    /**
     * Refill preconditions: firefighter is at base and water is below capacity.
     * Effects: water becomes capacity; position and fire state are unchanged.
     */
    private static final class RefillOperator extends Operator {
        private RefillOperator() {
            super("refill", new String[]{"at_base", "water_below_capacity"},
                    new String[]{"water_at_capacity"}, new String[]{"water_below_capacity"});
        }

        @Override
        protected Set<String> factsTrue(State state, Problem problem) {
            Set<String> facts = new HashSet<>();
            if (state.x == problem.baseX && state.y == problem.baseY) {
                facts.add("at_base");
            }
            if (state.water < problem.waterCapacity) {
                facts.add("water_below_capacity");
            }
            return facts;
        }

        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(state.x, state.y, problem.waterCapacity, state.firePresent);
        }

        @Override
        protected Action toAction(State before, State after) {
            return new Refill();
        }
    }

    /**
     * Extinguish preconditions: firefighter is at the target, fire is present
     * and water is at least the required amount. Effects: fire is removed and
     * water is reduced by the extinguishing cost.
     */
    private static final class ExtinguishOperator extends Operator {
        private final int fireX;
        private final int fireY;

        private ExtinguishOperator(int fireX, int fireY) {
            super("extinguish", new String[]{"at_fire", "fire_present", "water_sufficient"},
                    new String[]{"fire_extinguished"}, new String[]{"fire_present"});
            this.fireX = fireX;
            this.fireY = fireY;
        }

        @Override
        protected Set<String> factsTrue(State state, Problem problem) {
            Set<String> facts = new HashSet<>();
            if (state.x == problem.fireX && state.y == problem.fireY) {
                facts.add("at_fire");
            }
            if (state.firePresent) {
                facts.add("fire_present");
            }
            if (state.water >= problem.waterPerExtinguish) {
                facts.add("water_sufficient");
            }
            return facts;
        }

        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(state.x, state.y, state.water - problem.waterPerExtinguish, false);
        }

        @Override
        protected Action toAction(State before, State after) {
            return new Extinguish(fireX, fireY);
        }
    }

    public Optional<List<Action>> plan(
            int startX,
            int startY,
            int water,
            int fireX,
            int fireY,
            int baseX,
            int baseY,
            int width,
            int height,
            int waterCapacity,
            int waterPerExtinguish,
            Set<Vector2D> occupiedPositions) {
        if (width <= 0 || height <= 0
                || !inside(startX, startY, width, height)
                || !inside(fireX, fireY, width, height)
                || !inside(baseX, baseY, width, height)
                || water < 0 || water > waterCapacity
                || waterCapacity <= 0 || waterPerExtinguish <= 0) {
            return Optional.empty();
        }

        Set<Vector2D> blocked = new HashSet<>(occupiedPositions);
        blocked.remove(Vector2D.of(startX, startY));
        blocked.remove(Vector2D.of(fireX, fireY));
        Problem problem = new Problem(fireX, fireY, baseX, baseY, width, height,
                waterCapacity, waterPerExtinguish, blocked);
        State initial = new State(startX, startY, water, true);
        ArrayDeque<SearchNode> frontier = new ArrayDeque<>();
        Set<State> visited = new HashSet<>();
        frontier.addLast(new SearchNode(initial, null, null));
        visited.add(initial);

        while (!frontier.isEmpty()) {
            SearchNode current = frontier.removeFirst();
            if (!current.state.firePresent) {
                return Optional.of(reconstructPlan(current));
            }

            List<Operator> applicableOperators = applicableOperators(current.state, problem);
            for (Operator operator : applicableOperators) {
                if (!operator.applicable(current.state, problem)) {
                    continue;
                }
                State next = operator.apply(current.state, problem);
                if (visited.add(next)) {
                    frontier.addLast(new SearchNode(next, current,
                            operator.toAction(current.state, next)));
                }
            }
        }

        return Optional.empty();
    }

    private static List<Operator> applicableOperators(State state, Problem problem) {
        List<Operator> operators = new ArrayList<>();
        for (Orientation direction : Orientation.values()) {
            Vector2D destination = Vector2D.of(state.x, state.y).afterStep(1, direction);
            operators.add(new MoveOperator(destination.getX(), destination.getY()));
        }
        operators.add(new RefillOperator());
        operators.add(new ExtinguishOperator(problem.fireX, problem.fireY));
        return operators;
    }

    private static List<Action> reconstructPlan(SearchNode goal) {
        List<Action> actions = new ArrayList<>();
        for (SearchNode node = goal; node.previous != null; node = node.previous) {
            actions.add(node.action);
        }
        Collections.reverse(actions);
        return actions;
    }

    private static boolean inside(int x, int y, int width, int height) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }
}
