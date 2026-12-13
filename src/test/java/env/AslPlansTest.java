package env;

import jason.asSemantics.Agent;
import jason.asSyntax.Literal;
import jason.asSyntax.Plan;
import jason.asSyntax.PlanBody;
import jason.asSyntax.Trigger;
import org.junit.Test;

import java.io.File;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AslPlansTest {

    /** Checks that message-triggered plans consume incoming messages first. */
    @Test
    public void messageTriggeredPlansDeleteTheReceivedBeliefFirst() throws Exception {
        Agent firefighter = parse("src/main/asl/firefighter.asl");
        Agent dispatcher = parse("src/main/asl/dispatcher.asl");

        assertFirstStatementDeletesBelief(firefighter, "dispatch", 2);
        assertFirstStatementDeletesBelief(firefighter, "return_to_station", 0);
        assertFirstStatementDeletesBelief(dispatcher, "extinguished", 2);
        assertFirstStatementDeletesBelief(dispatcher, "task_failed", 2);
        assertFirstStatementDeletesBelief(dispatcher, "station_ready", 0);
        assertFirstStatementDeletesBelief(dispatcher, "return_failed", 0);
    }

    /** Checks that the essential firefighter and dispatcher goals are defined. */
    @Test
    public void keyAchievementPlansExist() throws Exception {
        Agent firefighter = parse("src/main/asl/firefighter.asl");
        Agent dispatcher = parse("src/main/asl/dispatcher.asl");

        assertHasAchievementPlan(firefighter, "attend", 2);
        assertHasAchievementPlan(firefighter, "execute_plan", 3);
        assertHasAchievementPlan(firefighter, "go_home", 0);
        assertHasAchievementPlan(dispatcher, "dispatch_loop", 0);
        assertHasAchievementPlan(dispatcher, "dispatch_next", 0);
    }

    /** Parses an ASL source file into a Jason agent. */
    private static Agent parse(String path) throws Exception {
        Agent agent = new Agent();
        agent.initAg();
        agent.parseAS(new File(path));
        return agent;
    }

    /** Asserts that every matching message plan first deletes its triggering belief. */
    private static void assertFirstStatementDeletesBelief(Agent agent, String functor, int arity) {
        List<Plan> plans = agent.getPL().getPlans();
        boolean found = false;
        for (Plan plan : plans) {
            Trigger trigger = plan.getTrigger();
            if (!trigger.isAddition()
                    || trigger.isAchvGoal()
                    || !hasSignature(trigger.getLiteral(), functor, arity)) {
                continue;
            }
            found = true;
            PlanBody first = plan.getBody();
            assertNotNull("Plan body missing for " + functor, first);
            assertEquals("Incoming " + functor + " must be consumed first",
                    PlanBody.BodyType.delBel, first.getBodyType());
            assertTrue(first.getBodyTerm() instanceof Literal);
            assertEquals(functor, ((Literal) first.getBodyTerm()).getFunctor());
        }
        assertTrue("No message plan found for +" + functor + "/" + arity, found);
    }

    /** Asserts that the agent defines an achievement plan with the given signature. */
    private static void assertHasAchievementPlan(Agent agent, String functor, int arity) {
        boolean found = agent.getPL().getPlans().stream()
                .map(Plan::getTrigger)
                .anyMatch(trigger -> trigger.isAddition()
                        && trigger.isAchvGoal()
                        && hasSignature(trigger.getLiteral(), functor, arity));
        assertTrue("Missing achievement plan +!" + functor + "/" + arity, found);
    }

    /** Checks whether a literal has the requested functor and arity. */
    private static boolean hasSignature(Literal literal, String functor, int arity) {
        return literal != null && literal.getFunctor().equals(functor) && literal.getArity() == arity;
    }
}
