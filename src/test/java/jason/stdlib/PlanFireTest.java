package jason.stdlib;

import jason.JasonException;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.ListTerm;
import jason.asSyntax.ListTermImpl;
import jason.asSyntax.NumberTerm;
import jason.asSyntax.Structure;
import jason.asSyntax.Term;
import jason.asSyntax.VarTerm;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlanFireTest {

    /** Checks that the action binds a valid plan ending at the requested fire. */
    @Test
    public void successfulExecutionUnifiesAPlanEndingAtTheTargetFire() throws Exception {
        plan_fire action = new plan_fire();
        Unifier unifier = new Unifier();
        VarTerm planVariable = new VarTerm("Plan");

        assertTrue((Boolean) action.execute(null, unifier, arguments(
                100, new ListTermImpl(), planVariable)));
        ListTerm plan = (ListTerm) planVariable.capply(unifier);
        assertFalse(plan.isEmpty());
        for (Term term : plan) {
            assertTrue(term instanceof Structure);
            Structure step = (Structure) term;
            assertTrue("Unexpected plan action: " + term,
                    "move".equals(step.getFunctor())
                            || "refill".equals(step.getFunctor())
                            || "extinguish".equals(step.getFunctor()));
            if ("move".equals(step.getFunctor())) {
                assertEquals(4, step.getArity());
            } else if ("refill".equals(step.getFunctor())) {
                assertEquals(0, step.getArity());
            } else {
                assertEquals(2, step.getArity());
            }
        }

        Structure last = (Structure) plan.get(plan.size() - 1);
        assertEquals("extinguish", last.getFunctor());
        assertEquals(2, (int) ((NumberTerm) last.getTerm(0)).solve());
        assertEquals(2, (int) ((NumberTerm) last.getTerm(1)).solve());
    }

    /** Checks that no plan is produced when the target is unreachable. */
    @Test
    public void surroundedFireReturnsFalse() throws Exception {
        plan_fire action = new plan_fire();
        Unifier unifier = new Unifier();
        VarTerm planVariable = new VarTerm("Plan");
        ListTermImpl occupied = new ListTermImpl();
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 5; x++) {
                if (!(x == 0 && y == 0) && !(x == 4 && y == 4) && !(x == 2 && y == 2)) {
                    occupied.add(ASSyntax.createStructure("pos",
                            ASSyntax.createNumber(x), ASSyntax.createNumber(y)));
                }
            }
        }

        assertFalse((Boolean) action.execute(null, unifier, arguments(100, occupied, planVariable)));
    }

    /** Checks that malformed occupied-cell entries are rejected. */
    @Test(expected = IllegalArgumentException.class)
    public void occupiedListRejectsTermsOtherThanPositions() throws Exception {
        new plan_fire().execute(null, new Unifier(),
                arguments(100, ASSyntax.parseList("[not_a_position]"), new VarTerm("Plan")));
    }

    /** Checks that Jason's argument-count exception is used for invalid arity. */
    @Test(expected = JasonException.class)
    public void wrongArgumentCountUsesJasonArgumentException() throws Exception {
        new plan_fire().execute(null, new Unifier(), new Term[12]);
    }

    /** Checks that an empty water tank requires refilling before extinguishing. */
    @Test
    public void planWithEmptyTankContainsRefillBeforeExtinguish() throws Exception {
        Unifier unifier = new Unifier();
        VarTerm planVariable = new VarTerm("Plan");
        Term[] args = arguments(4, 4, 0, 2, 2, 0, 0, 5, 5,
                new ListTermImpl(), planVariable);

        assertTrue((Boolean) new plan_fire().execute(null, unifier, args));
        ListTerm plan = (ListTerm) planVariable.capply(unifier);
        int refillIndex = -1;
        for (int index = 0; index < plan.size(); index++) {
            Term step = plan.get(index);
            if (step instanceof Literal && "refill".equals(((Literal) step).getFunctor())) {
                assertEquals(0, ((Literal) step).getArity());
                refillIndex = index;
                break;
            }
        }

        assertTrue("Plan must include a refill", refillIndex >= 0);
        Structure last = (Structure) plan.get(plan.size() - 1);
        assertEquals("extinguish", last.getFunctor());
        assertEquals(2, (int) ((NumberTerm) last.getTerm(0)).solve());
        assertEquals(2, (int) ((NumberTerm) last.getTerm(1)).solve());
        assertTrue("Refill must precede extinguishing", refillIndex < plan.size() - 1);
    }

    /** Creates planner arguments with the default start, target, base, and grid. */
    private static Term[] arguments(int water, ListTerm occupied, VarTerm plan) {
        return arguments(0, 0, water, 2, 2, 0, 0, 5, 5, occupied, plan);
    }

    /** Creates the full ordered argument list expected by the internal action. */
    private static Term[] arguments(int startX, int startY, int water,
                                    int fireX, int fireY, int baseX, int baseY,
                                    int gridWidth, int gridHeight,
                                    ListTerm occupied, VarTerm plan) {
        return new Term[]{
                ASSyntax.createNumber(startX),
                ASSyntax.createNumber(startY),
                ASSyntax.createNumber(water),
                ASSyntax.createNumber(100),
                ASSyntax.createNumber(25),
                ASSyntax.createNumber(fireX),
                ASSyntax.createNumber(fireY),
                ASSyntax.createNumber(baseX),
                ASSyntax.createNumber(baseY),
                ASSyntax.createNumber(gridWidth),
                ASSyntax.createNumber(gridHeight),
                occupied,
                plan
        };
    }

}
