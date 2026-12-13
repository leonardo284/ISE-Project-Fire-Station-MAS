package jason.stdlib;

import env.model.StripsPlanner;
import env.model.Vector2D;
import jason.asSemantics.DefaultInternalAction;
import jason.asSemantics.TransitionSystem;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.ListTerm;
import jason.asSyntax.ListTermImpl;
import jason.asSyntax.NumberTerm;
import jason.asSyntax.Structure;
import jason.asSyntax.Term;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class plan_fire extends DefaultInternalAction {

    private static final long serialVersionUID = 1L;

    /** Returns the exact arity accepted by this internal action. */
    @Override
    public int getMinArgs() {
        return 13;
    }

    /** Returns the exact arity accepted by this internal action. */
    @Override
    public int getMaxArgs() {
        return 13;
    }

    /** Builds a STRIPS plan from the agent state and unifies it with the output term. */
    @Override
    public Object execute(TransitionSystem ts, Unifier unifier, Term[] args) throws Exception {
        checkArguments(args);
        if (!(args[11] instanceof ListTerm)) {
            throw new IllegalArgumentException("The occupied-cells argument must be a list.");
        }

        Set<Vector2D> occupied = readOccupiedCells((ListTerm) args[11]);
        StripsPlanner planner = new StripsPlanner();
        Optional<List<StripsPlanner.Action>> result = planner.plan(
                number(args[0]), number(args[1]), number(args[2]),
                number(args[5]), number(args[6]),
                number(args[7]), number(args[8]),
                number(args[9]), number(args[10]),
                number(args[3]), number(args[4]),
                occupied);
        if (!result.isPresent()) {
            return false;
        }

        ListTermImpl plan = new ListTermImpl();
        for (StripsPlanner.Action action : result.get()) {
            if (action instanceof StripsPlanner.Move) {
                StripsPlanner.Move move = (StripsPlanner.Move) action;
                plan.add(ASSyntax.createStructure("move",
                        ASSyntax.createNumber(move.getFromX()),
                        ASSyntax.createNumber(move.getFromY()),
                        ASSyntax.createNumber(move.getToX()),
                        ASSyntax.createNumber(move.getToY())));
            } else if (action instanceof StripsPlanner.Refill) {
                plan.add(ASSyntax.createAtom("refill"));
            } else if (action instanceof StripsPlanner.Extinguish) {
                StripsPlanner.Extinguish extinguish = (StripsPlanner.Extinguish) action;
                plan.add(ASSyntax.createStructure("extinguish",
                        ASSyntax.createNumber(extinguish.getX()),
                        ASSyntax.createNumber(extinguish.getY())));
            }
        }
        return unifier.unifies(args[12], plan);
    }

    /** Converts a Jason numeric term to an integer value. */
    private static int number(Term term) throws Exception {
        return (int) ((NumberTerm) term).solve();
    }

    /** Parses the occupied-cell list and rejects entries that are not pos(X,Y). */
    private static Set<Vector2D> readOccupiedCells(ListTerm terms) throws Exception {
        Set<Vector2D> occupied = new HashSet<>();
        for (Term term : terms) {
            if (!(term instanceof Structure)) {
                throw new IllegalArgumentException("Occupied cells must be pos(X,Y) structures.");
            }
            Structure position = (Structure) term;
            if (!"pos".equals(position.getFunctor()) || position.getArity() != 2) {
                throw new IllegalArgumentException("Occupied cells must be pos(X,Y) structures.");
            }
            occupied.add(Vector2D.of(number(position.getTerm(0)), number(position.getTerm(1))));
        }
        return occupied;
    }
}
