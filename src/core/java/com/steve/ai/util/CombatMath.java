package com.steve.ai.util;

/**
 * Horizontal movement helper for the combat "unstuck" teleport.
 *
 * <p>The action used to divide by the horizontal target distance without
 * checking it. When a target was directly above or below the Steve, that
 * distance was zero and the teleport offset became NaN. This helper returns a
 * finite step or a zero step when no horizontal move makes sense.</p>
 */
public final class CombatMath {
    /** Below this horizontal distance the direction is numerically meaningless. */
    public static final double MIN_HORIZONTAL_DISTANCE = 1.0e-6;

    private CombatMath() {
    }

    /** Offset to add to the Steve's position; both components are finite. */
    public record Step(double dx, double dz) {
        public boolean isMoving() {
            return dx != 0.0 || dz != 0.0;
        }
    }

    /**
     * Computes a horizontal step toward the target, stopping at the attack range.
     *
     * @param targetX target's X coordinate
     * @param targetZ target's Z coordinate
     * @param steveX Steve's X coordinate
     * @param steveZ Steve's Z coordinate
     * @param attackRange distance at which the Steve can attack
     * @param maxStep maximum teleport distance in one step
     */
    public static Step teleportStep(double targetX, double targetZ, double steveX, double steveZ,
                                    double attackRange, double maxStep) {
        if (!areFinite(targetX, targetZ, steveX, steveZ) || !Double.isFinite(attackRange) || !Double.isFinite(maxStep)
                || maxStep <= 0.0 || attackRange < 0.0) {
            return new Step(0.0, 0.0);
        }
        double dx = targetX - steveX;
        double dz = targetZ - steveZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (!Double.isFinite(distance) || distance < MIN_HORIZONTAL_DISTANCE || distance <= attackRange) {
            return new Step(0.0, 0.0);
        }
        double move = Math.min(maxStep, distance - attackRange);
        if (!(move > 0.0) || !Double.isFinite(move)) {
            return new Step(0.0, 0.0);
        }
        return new Step(dx / distance * move, dz / distance * move);
    }

    private static boolean areFinite(double... values) {
        for (double value : values) {
            if (!Double.isFinite(value)) {
                return false;
            }
        }
        return true;
    }
}
