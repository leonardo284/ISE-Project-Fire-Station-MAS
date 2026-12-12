package env;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class FireStationModelImpl extends Arena2DModelImpl {

    private static final long FIRE_AGING_THRESHOLD_MILLIS = 15_000;
    public static final int WATER_CAPACITY = 100;
    public static final int WATER_PER_EXTINGUISH = 25;

    private final Map<Vector2D, Integer> fires = new LinkedHashMap<>();
    private final Map<Vector2D, Long> fireCreationTimes = new LinkedHashMap<>();
    private final Set<Vector2D> reservedFires = new LinkedHashSet<>();
    private final Map<String, Integer> waterLevels = new LinkedHashMap<>();
    private final Vector2D stationPosition = Vector2D.of(0, 0); // Caserma fissa
    private int nextFireNumber = 1;

    public FireStationModelImpl(int width, int height) {
        super(width, height);
    }

    public synchronized boolean addFire(Vector2D pos) {
        if (pos != null
                && isPositionInside(pos.getX(), pos.getY())
                && !isStationPosition(pos)
                && getAgentByPosition(pos).isEmpty()) {
            if (fires.containsKey(pos)) {
                return false;
            }
            fires.put(pos, nextFireNumber++);
            fireCreationTimes.put(pos, System.currentTimeMillis());
            return true;
        }
        return false;
    }

    @Override
    public synchronized boolean setAgentPose(String agent, int x, int y, Orientation orientation) {
        if (isPositionInside(x, y)) {
            Vector2D destination = Vector2D.of(x, y);
            if (agent.startsWith("civilian")
                    && (fires.containsKey(destination) || isStationPosition(destination))) {
                return false;
            }
        }
        return super.setAgentPose(agent, x, y, orientation);
    }

    @Override
    public synchronized boolean moveAgent(String agent, int stepSize, Direction direction) {
        Orientation newOrientation = getAgentDirection(agent).rotate(direction);
        Vector2D destination = getAgentPosition(agent).afterStep(stepSize, newOrientation);
        return setAgentPose(agent, destination.getX(), destination.getY(), newOrientation);
    }

    public synchronized boolean removeFire(Vector2D pos) {
        reservedFires.remove(pos);
        fireCreationTimes.remove(pos);
        return fires.remove(pos) != null;
    }

    public synchronized boolean extinguishFire(String agent) {
        Vector2D position = getAgentPosition(agent);
        int waterLevel = getWaterLevel(agent);
        if (waterLevel < WATER_PER_EXTINGUISH || !fires.containsKey(position)) {
            return false;
        }
        removeFire(position);
        waterLevels.put(agent, waterLevel - WATER_PER_EXTINGUISH);
        return true;
    }

    public synchronized int getWaterLevel(String agent) {
        return waterLevels.computeIfAbsent(agent, ignored -> WATER_CAPACITY);
    }

    public synchronized boolean refillWater(String agent) {
        if (!isStationPosition(getAgentPosition(agent))) {
            return false;
        }
        waterLevels.put(agent, WATER_CAPACITY);
        return true;
    }

    public synchronized Set<Vector2D> getFires() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(fires.keySet()));
    }

    public synchronized Set<Vector2D> getUnreservedFires() {
        Set<Vector2D> unreserved = new LinkedHashSet<>(fires.keySet());
        unreserved.removeAll(reservedFires);
        return Collections.unmodifiableSet(unreserved);
    }

    public synchronized double getFirePriority(Vector2D fire) {
        if (!fires.containsKey(fire)) {
            throw new IllegalArgumentException("No fire at position " + fire);
        }
        long ageMillis = Math.max(0, System.currentTimeMillis()
                - fireCreationTimes.getOrDefault(fire, System.currentTimeMillis()));
        return 1.0 + ageMillis / 1000.0;
    }

    public synchronized double getFireDispatchScore(String agent, Vector2D fire) {
        Vector2D agentPosition = getAgentPosition(agent);
        long deltaX = (long) fire.getX() - agentPosition.getX();
        long deltaY = (long) fire.getY() - agentPosition.getY();
        double distance = Math.sqrt((double) deltaX * deltaX + (double) deltaY * deltaY);
        double waterFactor = getWaterLevel(agent) >= WATER_PER_EXTINGUISH ? 1.0 : 0.5;
        return getFirePriority(fire) * waterFactor / (distance + 1.0);
    }

    public synchronized int getFireNumber(Vector2D pos) {
        Integer number = fires.get(pos);
        if (number == null) {
            throw new IllegalArgumentException("No fire at position " + pos);
        }
        return number;
    }

    public synchronized boolean reserveFire(Vector2D pos) {
        return fires.containsKey(pos) && reservedFires.add(pos);
    }

    public synchronized boolean releaseFire(Vector2D pos) {
        return !fires.containsKey(pos) || !reservedFires.contains(pos) || reservedFires.remove(pos);
    }

    public synchronized Optional<Vector2D> getNearestUnreservedFire(String agent) {
        Vector2D agentPosition = getAgentPosition(agent);
        long now = System.currentTimeMillis();
        Vector2D oldestWaiting = null;
        long oldestCreationTime = Long.MAX_VALUE;

        for (Vector2D fire : fires.keySet()) {
            if (reservedFires.contains(fire)) {
                continue;
            }
            long creationTime = fireCreationTimes.getOrDefault(fire, now);
            if (now - creationTime >= FIRE_AGING_THRESHOLD_MILLIS && creationTime < oldestCreationTime) {
                oldestCreationTime = creationTime;
                oldestWaiting = fire;
            }
        }
        if (oldestWaiting != null) {
            return Optional.of(oldestWaiting);
        }

        Vector2D nearest = null;
        long minimumDistance = Long.MAX_VALUE;

        for (Vector2D fire : fires.keySet()) {
            if (reservedFires.contains(fire)) {
                continue;
            }
            long deltaX = (long) fire.getX() - agentPosition.getX();
            long deltaY = (long) fire.getY() - agentPosition.getY();
            long distance = deltaX * deltaX + deltaY * deltaY;
            if (distance < minimumDistance) {
                minimumDistance = distance;
                nearest = fire;
            }
        }

        return Optional.ofNullable(nearest);
    }

    public synchronized Optional<Vector2D> getHighestPriorityUnreservedFire() {
        long now = System.currentTimeMillis();
        Vector2D oldestWaiting = null;
        long oldestCreationTime = Long.MAX_VALUE;

        for (Vector2D fire : fires.keySet()) {
            if (reservedFires.contains(fire)) {
                continue;
            }
            long creationTime = fireCreationTimes.getOrDefault(fire, now);
            if (now - creationTime >= FIRE_AGING_THRESHOLD_MILLIS && creationTime < oldestCreationTime) {
                oldestCreationTime = creationTime;
                oldestWaiting = fire;
            }
        }
        if (oldestWaiting != null) {
            return Optional.of(oldestWaiting);
        }

        Vector2D nearest = null;
        long minimumDistance = Long.MAX_VALUE;
        long earliestCreationTime = Long.MAX_VALUE;
        for (Vector2D fire : fires.keySet()) {
            if (reservedFires.contains(fire)) {
                continue;
            }
            long deltaX = (long) fire.getX() - stationPosition.getX();
            long deltaY = (long) fire.getY() - stationPosition.getY();
            long distance = deltaX * deltaX + deltaY * deltaY;
            long creationTime = fireCreationTimes.getOrDefault(fire, now);
            if (distance < minimumDistance
                    || (distance == minimumDistance && creationTime < earliestCreationTime)) {
                minimumDistance = distance;
                earliestCreationTime = creationTime;
                nearest = fire;
            }
        }
        return Optional.ofNullable(nearest);
    }

    public Vector2D getStationPosition() {
        return stationPosition;
    }

    public Vector2D getStationPosition(String agent) {
        if ("dispatcher".equals(agent)) {
            return stationPosition;
        }
        if (agent.startsWith("firefighter")) {
            String suffix = agent.substring("firefighter".length());
            int row = suffix.matches("\\d+") ? Integer.parseInt(suffix) : 1;
            Vector2D position = Vector2D.of(0, row);
            if (isPositionInside(position)) {
                return position;
            }
        }
        throw new IllegalArgumentException("No station slot for agent: " + agent);
    }

    public boolean isStationPosition(Vector2D position) {
        return position.getX() == 0 && position.getY() >= 0 && position.getY() <= 2
                && isPositionInside(position);
    }

    public Set<Vector2D> getStationPositions() {
        Set<Vector2D> positions = new LinkedHashSet<>();
        for (int row = 0; row <= 2 && row < getHeight(); row++) {
            positions.add(Vector2D.of(0, row));
        }
        return Collections.unmodifiableSet(positions);
    }

    public synchronized Vector2D getRandomCivilianPosition() {
        List<Vector2D> available = new ArrayList<>();
        for (int y = 0; y < getHeight(); y++) {
            for (int x = 0; x < getWidth(); x++) {
                Vector2D position = Vector2D.of(x, y);
                if (!isStationPosition(position)
                        && !fires.containsKey(position)
                        && getAgentByPosition(position).isEmpty()) {
                    available.add(position);
                }
            }
        }
        Collections.shuffle(available);
        if (available.isEmpty()) {
            throw new IllegalStateException("No free cell available for civilian " +
                    "(grid may be too small for the station and agents)");
        }
        return available.get(0);
    }
}