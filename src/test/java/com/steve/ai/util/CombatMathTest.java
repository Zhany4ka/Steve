package com.steve.ai.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatMathTest {

    @Test
    void movesTowardATargetBeyondAttackRange() {
        CombatMath.Step step = CombatMath.teleportStep(10, 0, 0, 0, 3.5, 4.0);
        assertEquals(4.0, step.dx(), 1e-9);
        assertEquals(0.0, step.dz(), 1e-9);
        assertTrue(step.isMoving());
    }

    @Test
    void stopsAtAttackRange() {
        CombatMath.Step step = CombatMath.teleportStep(4, 0, 0, 0, 3.5, 4.0);
        assertEquals(0.5, step.dx(), 1e-9);
        assertEquals(0.0, step.dz(), 1e-9);
    }

    @Test
    void movesDiagonallyAlongTheLineToTheTarget() {
        CombatMath.Step step = CombatMath.teleportStep(3, 4, 0, 0, 0.0, 10.0);
        assertEquals(3.0, step.dx(), 1e-9);
        assertEquals(4.0, step.dz(), 1e-9);
    }

    @Test
    void noMovementWhenAlreadyInAttackRange() {
        CombatMath.Step step = CombatMath.teleportStep(2, 0, 0, 0, 3.5, 4.0);
        assertEquals(0.0, step.dx(), 0.0);
        assertEquals(0.0, step.dz(), 0.0);
        assertFalse(step.isMoving());
    }

    @Test
    void noMovementWhenTargetIsDirectlyAboveOrBelow() {
        CombatMath.Step step = CombatMath.teleportStep(5, 5, 5, 5, 3.5, 4.0);
        assertEquals(0.0, step.dx(), 0.0);
        assertEquals(0.0, step.dz(), 0.0);
        assertTrue(Double.isFinite(step.dx()));
        assertTrue(Double.isFinite(step.dz()));
    }

    @Test
    void noMovementForNumericallyNegligibleHorizontalDistance() {
        CombatMath.Step step = CombatMath.teleportStep(1e-9, 0, 0, 0, 0.0, 4.0);
        assertFalse(step.isMoving());
    }

    @Test
    void rejectsNonPositiveStepOrNegativeRange() {
        assertFalse(CombatMath.teleportStep(10, 0, 0, 0, 3.5, 0.0).isMoving());
        assertFalse(CombatMath.teleportStep(10, 0, 0, 0, 3.5, -1.0).isMoving());
        assertFalse(CombatMath.teleportStep(10, 0, 0, 0, -0.5, 4.0).isMoving());
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        assertFalse(CombatMath.teleportStep(Double.NaN, 0, 0, 0, 3.5, 4.0).isMoving());
        assertFalse(CombatMath.teleportStep(10, 0, 0, 0, 3.5, Double.POSITIVE_INFINITY).isMoving());
        assertFalse(CombatMath.teleportStep(Double.POSITIVE_INFINITY, 0, 0, 0, 3.5, 4.0).isMoving());
    }

    @Test
    void stepLengthIsBoundedByMaxStep() {
        CombatMath.Step step = CombatMath.teleportStep(1000, 1000, 0, 0, 3.5, 4.0);
        double length = Math.sqrt(step.dx() * step.dx() + step.dz() * step.dz());
        assertTrue(length <= 4.0 + 1e-9);
        assertTrue(length > 3.9);
        assertTrue(step.dx() > 0 && step.dz() > 0);
    }
}
