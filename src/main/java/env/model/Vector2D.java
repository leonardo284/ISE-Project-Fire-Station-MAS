package env.model;

import java.util.Objects;
import java.util.Random;

public final class Vector2D {
    private final int x;
    private final int y;
    private static final Random RAND = new Random();

    /** Creates a vector with the specified coordinates. */
    public static Vector2D of(int x, int y) {
        return new Vector2D(x, y);
    }

    /** Creates a random vector inside the specified exclusive bounds. */
    public static Vector2D random(int maxX, int maxY) {
        return new Vector2D(RAND.nextInt(maxX), RAND.nextInt(maxY));
    }

    /** Creates a vector from its integer coordinates. */
    private Vector2D(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /** Returns the horizontal coordinate. */
    public int getX() {
        return x;
    }

    /** Returns the vertical coordinate. */
    public int getY() {
        return y;
    }

    /** Compares this vector with another object by coordinates. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Vector2D that = (Vector2D) o;
        return x == that.x &&
                y == that.y;
    }

    /** Computes a hash consistent with coordinate-based equality. */
    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    /** Formats this vector as a coordinate pair. */
    @Override
    public String toString() {
        return String.format("(%d, %d)", x, y);
    }

    /** Scales both coordinates by the supplied factor. */
    public Vector2D times(int factor) {
        return new Vector2D(x * factor, y * factor);
    }

    /** Adds the coordinates of another vector. */
    public Vector2D plus(Vector2D other) {
        return new Vector2D(x + other.x, y + other.y);
    }

    /** Subtracts the coordinates of another vector. */
    public Vector2D minus(Vector2D other) {
        return new Vector2D(x - other.x, y - other.y);
    }

    /** Adds coordinate offsets to this vector. */
    public Vector2D plus(int x, int y) {
        return new Vector2D(this.x + x, this.y + y);
    }

    /** Subtracts coordinate offsets from this vector. */
    public Vector2D minus(int x, int y) {
        return new Vector2D(this.x - x, this.y - y);
    }

    /** Advances by the specified number of steps in the given orientation. */
    public Vector2D afterStep(int stepSize, Orientation orientation) {
        return this.plus(orientation.asVector().times(stepSize));
    }
}