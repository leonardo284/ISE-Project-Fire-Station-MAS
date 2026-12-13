package env.model;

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

        /** Creates a move action between two grid coordinates. */
        public Move(int fromX, int fromY, int toX, int toY) {
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
        }

        /** Returns the move's starting horizontal coordinate. */
        public int getFromX() {
            return fromX;
        }

        /** Returns the move's starting vertical coordinate. */
        public int getFromY() {
            return fromY;
        }

        /** Returns the move's destination horizontal coordinate. */
        public int getToX() {
            return toX;
        }

        /** Returns the move's destination vertical coordinate. */
        public int getToY() {
            return toY;
        }

        /** Formats the move in the planner's action notation. */
        @Override
        public String toString() {
            return "move(" + fromX + "," + fromY + "," + toX + "," + toY + ")";
        }
    }

    public static final class Refill implements Action {
        /** Formats the refill in the planner's action notation. */
        @Override
        public String toString() {
            return "refill";
        }
    }

    public static final class Extinguish implements Action {
        private final int x;
        private final int y;

        /** Creates an extinguish action targeting the specified cell. */
        public Extinguish(int x, int y) {
            this.x = x;
            this.y = y;
        }

        /** Returns the target fire's horizontal coordinate. */
        public int getX() {
            return x;
        }

        /** Returns the target fire's vertical coordinate. */
        public int getY() {
            return y;
        }

        /** Formats the extinguish action in the planner's action notation. */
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

        /** Creates a search state from position, water, and fire status. */
        private State(int x, int y, int water, boolean firePresent) {
            this.x = x;
            this.y = y;
            this.water = water;
            this.firePresent = firePresent;
        }

        /** Compares search states by all planning-relevant fields. */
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

        /** Computes a hash consistent with the search-state equality definition. */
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

        /** Stores the goal, grid, water, and occupancy constraints for planning. */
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

        /** Links a search state to the action and node that reached it. */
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

        /** Stores the STRIPS facts and effects associated with an operator. */
        private Operator(String name, String[] preconditions, String[] addList, String[] deleteList) {
            this.name = name;
            this.preconditions = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(preconditions)));
            this.addList = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(addList)));
            this.deleteList = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(deleteList)));
        }

        /** Checks whether all operator preconditions hold in the current state. */
        private boolean applicable(State state, Problem problem) {
            return factsTrue(state, problem).containsAll(preconditions);
        }

        /** Returns the facts true for this operator in the given state. */
        protected abstract Set<String> factsTrue(State state, Problem problem);

        /** Applies this operator's effects after checking its preconditions. */
        private State apply(State state, Problem problem) {
            if (!applicable(state, problem)) {
                throw new IllegalStateException("Operator is not applicable: " + name);
            }
            return applyEffects(state, problem);
        }

        /** Produces the state resulting from this operator's effects. */
        protected abstract State applyEffects(State state, Problem problem);

        /** Converts the state transition into an executable planner action. */
        protected abstract Action toAction(State before, State after);
    }

    /**
     * Move preconditions: destination is in bounds, adjacent and unoccupied.
     * Effects: replace the current position with the destination position.
     */
    private static final class MoveOperator extends Operator {
        private final int toX;
        private final int toY;

        /** Creates a move operator with the requested destination coordinates. */
        private MoveOperator(int toX, int toY) {
            super("move", new String[]{"at_current", "destination_inside", "destination_unoccupied", "adjacent"},
                    new String[]{"at_destination"}, new String[]{"at_current"});
            this.toX = toX;
            this.toY = toY;
        }

        /** Determines the move operator's preconditions from the current state. */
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

        /** Applies the move by updating the state coordinates. */
        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(toX, toY, state.water, state.firePresent);
        }

        /** Creates the executable move corresponding to this transition. */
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
        /** Creates a refill operator requiring the agent to be at base. */
        private RefillOperator() {
            super("refill", new String[]{"at_base", "water_below_capacity"},
                    new String[]{"water_at_capacity"}, new String[]{"water_below_capacity"});
        }

        /** Determines whether refilling is possible in the current state. */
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

        /** Fills the water tank while preserving position and fire status. */
        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(state.x, state.y, problem.waterCapacity, state.firePresent);
        }

        /** Creates the executable refill action for this transition. */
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

        /** Creates an operator targeting the specified fire. */
        private ExtinguishOperator(int fireX, int fireY) {
            super("extinguish", new String[]{"at_fire", "fire_present", "water_sufficient"},
                    new String[]{"fire_extinguished"}, new String[]{"fire_present"});
            this.fireX = fireX;
            this.fireY = fireY;
        }

        /** Determines whether the target fire can be extinguished now. */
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

        /** Removes the fire and subtracts the required water from the state. */
        @Override
        protected State applyEffects(State state, Problem problem) {
            return new State(state.x, state.y, state.water - problem.waterPerExtinguish, false);
        }

        /** Creates the executable extinguish action for this transition. */
        @Override
        protected Action toAction(State before, State after) {
            return new Extinguish(fireX, fireY);
        }
    }

    /** Searches for a legal move, refill, and extinguish sequence for one fire. */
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

    /** Creates the possible movement, refill, and extinguish operators. */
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

    /** Reconstructs the ordered action list by following predecessor nodes. */
    private static List<Action> reconstructPlan(SearchNode goal) {
        List<Action> actions = new ArrayList<>();
        for (SearchNode node = goal; node.previous != null; node = node.previous) {
            actions.add(node.action);
        }
        Collections.reverse(actions);
        return actions;
    }

    /** Checks whether a coordinate lies inside the planner's grid bounds. */
    private static boolean inside(int x, int y, int width, int height) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }
}
