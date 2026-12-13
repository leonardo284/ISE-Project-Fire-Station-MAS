package env.model;

import java.util.*;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

public class Arena2DModelImpl implements Arena2DModel {

    private static class Pose {
        private final Vector2D position;
        private final Orientation orientation;

        /** Creates a pose from a position and orientation. */
        public Pose(Vector2D position, Orientation orientation) {
            this.position = Objects.requireNonNull(position);
            this.orientation = Objects.requireNonNull(orientation);
        }

        /** Returns the position stored in this pose. */
        public Vector2D getPosition() {
            return position;
        }

        /** Returns the orientation stored in this pose. */
        public Orientation getOrientation() {
            return orientation;
        }

        /** Compares this pose with another object by position and orientation. */
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Pose pose = (Pose) o;
            return position.equals(pose.position) && orientation == pose.orientation;
        }

        /** Computes a hash consistent with the pose equality definition. */
        @Override
        public int hashCode() {
            return Objects.hash(position, orientation);
        }

        /** Formats this pose for diagnostic output. */
        @Override
        public String toString() {
            return "Pose{" + "position=" + position + ", direction=" + orientation + '}';
        }
    }

    private final Map<String, Pose> agentPoses = Collections.synchronizedMap(new HashMap<>());
    private final int width;
    private final int height;
    private final BiFunction<Vector2D, Vector2D, Boolean> neighbourhoodFunction;
    private int actionDelayMillis = 500;
    private double slideProbability = 0d;

    /** Creates a model with the default eight-direction neighbourhood rule. */
    public Arena2DModelImpl(int width, int height) {
        this(width, height, (a, b) -> {
            Vector2D distanceVector = b.minus(a);
            return Math.abs(distanceVector.getX()) <= 1 && Math.abs(distanceVector.getY()) <= 1;
        });
    }

    /** Creates a model using a caller-supplied neighbourhood rule. */
    public Arena2DModelImpl(int width, int height, BiFunction<Vector2D, Vector2D, Boolean> neighbourhoodFunction) {
        this.width = width;
        this.height = height;
        this.neighbourhoodFunction = Objects.requireNonNull(neighbourhoodFunction);
    }

    /** Checks whether an agent is present in the model. */
    @Override
    public boolean containsAgent(String name) {
        return agentPoses.containsKey(name);
    }

    /** Returns the names of all agents in the model. */
    @Override
    public Set<String> getAllAgents() {
        return agentPoses.keySet();
    }

    /** Returns the configured grid width. */
    @Override
    public int getWidth() {
        return width;
    }

    /** Returns the configured grid height. */
    @Override
    public int getHeight() {
        return height;
    }

    /** Checks whether the specified coordinates are inside the grid. */
    @Override
    public boolean isPositionInside(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    /** Throws an exception when the requested agent is not registered. */
    private void ensureAgentExists(String agent) {
        if (!containsAgent(agent)) {
            throw new IllegalArgumentException("No such an agent: " + agent);
        }
    }

    /** Returns the current position of the requested agent. */
    @Override
    public Vector2D getAgentPosition(String agent) {
        synchronized (agentPoses) {
            ensureAgentExists(agent);
            return agentPoses.get(agent).getPosition();
        }
    }

    /** Returns the current orientation of the requested agent. */
    @Override
    public Orientation getAgentDirection(String agent) {
        synchronized (agentPoses) {
            ensureAgentExists(agent);
            return agentPoses.get(agent).getOrientation();
        }
    }

    /** Updates an agent's position while preserving its orientation. */
    private void setAgentPosition(String agent, Vector2D position) {
        synchronized (agentPoses) {
            Pose currentPose = agentPoses.get(agent);
            agentPoses.put(agent, new Pose(position, currentPose.getOrientation()));
        }
    }

    /** Updates an agent's orientation while preserving its position. */
    private void setAgentDirection(String agent, Orientation orientation) {
        synchronized (agentPoses) {
            Pose currentPose = agentPoses.get(agent);
            agentPoses.put(agent, new Pose(currentPose.getPosition(), orientation));
        }
    }

    /** Finds the agent occupying the specified position, if any. */
    @Override
    public Optional<String> getAgentByPosition(Vector2D position) {
        synchronized (agentPoses) {
            return agentPoses.entrySet().stream()
                    .filter(it -> it.getValue().getPosition().equals(position))
                    .map(Map.Entry::getKey)
                    .findFirst();
        }
    }

    /** Registers or moves an agent, rejecting invalid or occupied positions. */
    @Override
    public boolean setAgentPose(String agent, int x, int y, Orientation orientation) {
        synchronized (agentPoses) {
            if (containsAgent(agent)) {
                setAgentDirection(agent, orientation);
                if (isPositionInside(x, y)) {
                    Vector2D position = Vector2D.of(x, y);
                    if (!getAgentByPosition(position).isPresent()) {
                        setAgentPosition(agent, position);
                        return true;
                    }
                }
                return false;
            }
            agentPoses.put(agent, new Pose(Vector2D.of(x, y), orientation));
            return true;
        }
    }

    /** Applies the configured rule to check whether two agents are neighbours. */
    @Override
    public boolean areAgentsNeighbours(String agent, String neighbour) {
        if (!containsAgent(agent) || !containsAgent(neighbour)) return false;
        Vector2D agentPosition = getAgentPosition(agent);
        Vector2D neighbourPosition = getAgentPosition(neighbour);
        return neighbourhoodFunction.apply(agentPosition, neighbourPosition);
    }

    /** Returns the delay applied between actions. */
    @Override
    public int getActionDelayMillis() {
        return actionDelayMillis;
    }

    /** Sets the action delay, clamped to the supported range. */
    @Override
    public void setActionDelayMillis(int delayMillis) {
        this.actionDelayMillis = Math.max(Math.min(3000, delayMillis), 16);
    }

    /** Returns the configured slide probability. */
    @Override
    public double getSlideProbability() {
        return slideProbability;
    }

    /** Sets the slide probability, clamped between zero and one. */
    @Override
    public void setSlideProbability(double slideProbability) {
        this.slideProbability = Math.max(Math.min(1d, slideProbability), 0d);
    }
}