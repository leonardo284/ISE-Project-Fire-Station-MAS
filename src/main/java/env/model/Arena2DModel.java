package env.model;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public interface Arena2DModel {
    /** Returns whether the named agent has been registered. */
    boolean containsAgent(String name);

    /** Returns the names of all registered agents. */
    Set<String> getAllAgents();

    /** Returns the grid width. */
    int getWidth();

    /** Returns the grid height. */
    int getHeight();

    /** Checks whether the coordinates fall within the grid. */
    boolean isPositionInside(int x, int y);

    /** Checks whether the position falls within the grid. */
    default boolean isPositionInside(Vector2D position) {
        return isPositionInside(position.getX(), position.getY());
    }
    /** Checks whether the coordinates fall outside the grid. */
    default boolean isPositionOutside(int x, int y) {
        return !isPositionInside(x, y);
    }
    /** Checks whether the position falls outside the grid. */
    default boolean isPositionOutside(Vector2D position) {
        return isPositionOutside(position.getX(), position.getY());
    }
    /** Returns the current position of an agent. */
    Vector2D getAgentPosition(String agent);

    /** Finds the agent occupying a position, if any. */
    Optional<String> getAgentByPosition(Vector2D position);

    /** Returns the current orientation of an agent. */
    Orientation getAgentDirection(String agent);

    /** Sets an agent's position and orientation using grid coordinates. */
    boolean setAgentPose(String agent, int x, int y, Orientation orientation);

    /** Sets an agent's position and orientation using a vector. */
    default boolean setAgentPose(String agent, Vector2D position, Orientation orientation) {
        return setAgentPose(agent, position.getX(), position.getY(), orientation);
    }
    /** Places an agent at a randomly selected grid position and orientation. */
    default boolean setAgentPoseRandomly(String agent) {
        return setAgentPose(agent, Vector2D.random(getWidth(), getHeight()), Orientation.random());
    }
    /** Moves an agent in a relative direction by the given number of cells. */
    default boolean moveAgent(String agent, int stepSize, Direction direction) {
        final Orientation newOrientation = getAgentDirection(agent).rotate(direction);
        return setAgentPose(agent, getAgentPosition(agent).afterStep(stepSize, newOrientation), newOrientation);
    }
    /** Checks whether two named agents are neighbours. */
    boolean areAgentsNeighbours(String agent, String neighbour);

    /** Returns all agents that are neighbours of the specified agent. */
    default Set<String> getAgentNeighbours(String agent) {
        return getAllAgents().stream()
                .filter(it -> !it.equals(agent))
                .filter(other -> areAgentsNeighbours(agent, other))
                .collect(Collectors.toSet());
    }
    /** Returns the configured delay between environment actions. */
    int getActionDelayMillis();

    /** Sets the delay between environment actions. */
    void setActionDelayMillis(int delayMillis);

    /** Returns the probability that a movement slides. */
    double getSlideProbability();

    /** Sets the probability that a movement slides. */
    void setSlideProbability(double value);
}