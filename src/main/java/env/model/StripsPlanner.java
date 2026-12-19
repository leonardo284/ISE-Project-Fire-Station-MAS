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
        private final Set<Fact> facts;
        private final int hashCode;

        /** Creates an immutable search state from its true facts. */
        private State(Set<Fact> facts) {
            this.facts = Collections.unmodifiableSet(new HashSet<>(facts));
            this.hashCode = this.facts.hashCode();
        }

        /** Returns the fact with the requested predicate. */
        private Fact fact(String predicate) {
            for (Fact fact : facts) {
                if (fact.predicate.equals(predicate)) {
                    return fact;
                }
            }
            throw new IllegalStateException("State is missing fact: " + predicate);
        }

        /** Compares search states by their fact sets. */
        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof State)) {
                return false;
            }
            State state = (State) other;
            return facts.equals(state.facts);
        }

        /** Computes a hash consistent with fact-set equality. */
        @Override
        public int hashCode() {
            return hashCode;
        }
    }

    private static final class Fact {
        private final String predicate;
        private final int[] arguments;
        private final int hashCode;

        /** Creates a fact from a predicate and its integer arguments. */
        private Fact(String predicate, int... arguments) {
            this.predicate = predicate;
            this.arguments = arguments.clone();
            this.hashCode = 31 * predicate.hashCode() + Arrays.hashCode(this.arguments);
        }

        private static Fact at(int x, int y) {
            return new Fact("at", x, y);
        }

        private static Fact water(int amount) {
            return new Fact("water", amount);
        }

        private static Fact firePresent() {
            return new Fact("fire_present");
        }

        private static Fact fireExtinguished() {
            return new Fact("fire_extinguished");
        }

        private int argument(int index) {
            return arguments[index];
        }

        /** Compares facts by predicate and arguments. */
        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Fact)) {
                return false;
            }
            Fact fact = (Fact) other;
            return predicate.equals(fact.predicate) && Arrays.equals(arguments, fact.arguments);
        }

        /** Computes a hash consistent with fact equality. */
        @Override
        public int hashCode() {
            return hashCode;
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

    private static final class GroundOperator {
        private final Action action;
        private final Set<Fact> preconditions;
        private final Set<Fact> addList;
        private final Set<Fact> deleteList;

        /** Stores an action and its grounded STRIPS facts and effects. */
        private GroundOperator(Action action, Set<Fact> preconditions,
                               Set<Fact> addList, Set<Fact> deleteList) {
            this.action = action;
            this.preconditions = Collections.unmodifiableSet(new HashSet<>(preconditions));
            this.addList = Collections.unmodifiableSet(new HashSet<>(addList));
            this.deleteList = Collections.unmodifiableSet(new HashSet<>(deleteList));
        }

        /** Checks whether all grounded preconditions are present in the state. */
        private boolean applicable(State state) {
            return state.facts.containsAll(preconditions);
        }

        /** Applies the grounded STRIPS effects to produce the successor state. */
        private State apply(State state) {
            Set<Fact> successor = new HashSet<>(state.facts);
            successor.removeAll(deleteList);
            successor.addAll(addList);
            return new State(successor);
        }
    }

    /**
     * Move schema: pre {at(x,y)}, add {at(x2,y2)}, del {at(x,y)}.
     * Grounds one valid, unblocked destination per orientation in enum order.
     */
    private static final class MoveSchema {
        private static List<GroundOperator> ground(State state, Problem problem) {
            List<GroundOperator> operators = new ArrayList<>();
            Fact current = state.fact("at");
            int x = current.argument(0);
            int y = current.argument(1);
            for (Orientation direction : Orientation.values()) {
                Vector2D destination = Vector2D.of(x, y).afterStep(1, direction);
                int toX = destination.getX();
                int toY = destination.getY();
                if (!inside(toX, toY, problem.width, problem.height)
                        || problem.blocked.contains(destination)) {
                    continue;
                }
                Fact destinationFact = Fact.at(toX, toY);
                operators.add(new GroundOperator(new Move(x, y, toX, toY),
                        facts(current), facts(destinationFact), facts(current)));
            }
            return operators;
        }
    }

    /**
     * Refill schema: pre {at(baseX,baseY), water(w)}, add {water(capacity)},
     * del {water(w)} when w is below capacity.
     */
    private static final class RefillSchema {
        private static List<GroundOperator> ground(State state, Problem problem) {
            Fact currentWater = state.fact("water");
            if (currentWater.argument(0) >= problem.waterCapacity) {
                return Collections.emptyList();
            }
            return Collections.singletonList(new GroundOperator(new Refill(),
                    facts(Fact.at(problem.baseX, problem.baseY), currentWater),
                    facts(Fact.water(problem.waterCapacity)), facts(currentWater)));
        }
    }

    /**
     * Extinguish schema: pre {at(fireX,fireY), fire_present, water(w)},
     * add {fire_extinguished, water(w-cost)}, del {fire_present, water(w)}
     * when w is at least the extinguishing cost.
     */
    private static final class ExtinguishSchema {
        private static List<GroundOperator> ground(State state, Problem problem) {
            Fact currentWater = state.fact("water");
            int water = currentWater.argument(0);
            if (water < problem.waterPerExtinguish) {
                return Collections.emptyList();
            }
            return Collections.singletonList(new GroundOperator(
                    new Extinguish(problem.fireX, problem.fireY),
                    facts(Fact.at(problem.fireX, problem.fireY), Fact.firePresent(), currentWater),
                    facts(Fact.fireExtinguished(), Fact.water(water - problem.waterPerExtinguish)),
                    facts(Fact.firePresent(), currentWater)));
        }
    }

    private static Set<Fact> facts(Fact... facts) {
        return new HashSet<>(Arrays.asList(facts));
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
        State initial = new State(facts(Fact.at(startX, startY), Fact.water(water), Fact.firePresent()));
        ArrayDeque<SearchNode> frontier = new ArrayDeque<>();
        Set<State> visited = new HashSet<>();
        frontier.addLast(new SearchNode(initial, null, null));
        visited.add(initial);

        while (!frontier.isEmpty()) {
            SearchNode current = frontier.removeFirst();
            if (current.state.facts.contains(Fact.fireExtinguished())) {
                return Optional.of(reconstructPlan(current));
            }

            List<GroundOperator> operators = new ArrayList<>();
            operators.addAll(MoveSchema.ground(current.state, problem));
            operators.addAll(RefillSchema.ground(current.state, problem));
            operators.addAll(ExtinguishSchema.ground(current.state, problem));
            for (GroundOperator operator : operators) {
                if (!operator.applicable(current.state)) {
                    continue;
                }
                State next = operator.apply(current.state);
                if (visited.add(next)) {
                    frontier.addLast(new SearchNode(next, current, operator.action));
                }
            }
        }

        return Optional.empty();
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
