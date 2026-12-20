package com.modernairliners.entity;

/**
 * Pure deterministic simulation math for modern jetliners (unit-tested without a Minecraft world).
 */
public final class AirlinerSimulationMath {
    private static final float GEAR_STEP_PER_TICK = 0.045f;
    private static final float DROOP_NOSE_STEP_PER_TICK = 0.035f;
    private static final float REVERSER_STEP_PER_TICK = 0.12f;
    private static final float AFTERBURNER_STEP_PER_TICK = 0.10f;

    private AirlinerSimulationMath() {
    }

    /**
     * Moves current toward target by at most maxStep per tick, clamped to [0, 1].
     */
    public static float approach(float current, float target, float maxStep) {
        float clampedTarget = Math.clamp(target, 0.0f, 1.0f);
        if (current < clampedTarget) {
            return Math.min(clampedTarget, current + maxStep);
        }
        if (current > clampedTarget) {
            return Math.max(clampedTarget, current - maxStep);
        }
        return clampedTarget;
    }

    /**
     * Landing gear deploys on the ground or during low-altitude approach (<= 10 blocks AGL)
     * below cruise speed, and retracts once climbing cleanly into flight.
     */
    public static float computeGearTarget(boolean onGround, double altitudeAboveGround, double horizontalSpeed) {
        if (onGround) {
            return 1.0f;
        }
        if (altitudeAboveGround <= 10.0 && horizontalSpeed < 1.15) {
            return 1.0f;
        }
        return 0.0f;
    }

    public static float stepGear(float current, boolean onGround, double altitudeAboveGround, double horizontalSpeed) {
        return approach(current, computeGearTarget(onGround, altitudeAboveGround, horizontalSpeed), GEAR_STEP_PER_TICK);
    }

    /**
     * Concorde droop nose lowers (1.0 -> 12.5 deg) on ground and during slow approach/climb,
     * then streamlines smoothly to 0.0 as airspeed rises.
     */
    public static float computeDroopNoseTarget(boolean hasDroopNose, boolean onGround, double horizontalSpeed, double altitudeAboveGround) {
        if (!hasDroopNose) {
            return 0.0f;
        }
        if (onGround) {
            return 1.0f;
        }
        if (altitudeAboveGround <= 14.0 && horizontalSpeed < 0.70) {
            return 1.0f;
        }
        if (horizontalSpeed <= 0.45) {
            return 1.0f;
        }
        if (horizontalSpeed >= 0.95) {
            return 0.0f;
        }
        return (float) ((0.95 - horizontalSpeed) / 0.50);
    }

    public static float stepDroopNose(float current, boolean hasDroopNose, boolean onGround, double horizontalSpeed, double altitudeAboveGround) {
        return approach(current, computeDroopNoseTarget(hasDroopNose, onGround, horizontalSpeed, altitudeAboveGround), DROOP_NOSE_STEP_PER_TICK);
    }

    /**
     * Thrust reversers engage on ground when pilot commands braking (movementY < -0.05) above taxi speed.
     */
    public static boolean isThrustReverserActive(boolean onGround, float movementY, double horizontalSpeed, double minSpeed) {
        return onGround && movementY < -0.05f && horizontalSpeed > minSpeed;
    }

    public static float stepReverser(float current, boolean active) {
        return approach(current, active ? 1.0f : 0.0f, REVERSER_STEP_PER_TICK);
    }

    /**
     * Concorde afterburner engages smoothly above 78% engine power when not reversing.
     */
    public static float computeAfterburnerTarget(boolean hasAfterburner, float enginePower, boolean reversing) {
        if (!hasAfterburner || reversing || enginePower <= 0.78f) {
            return 0.0f;
        }
        return Math.clamp((enginePower - 0.78f) / 0.22f, 0.0f, 1.0f);
    }

    public static float stepAfterburner(float current, boolean hasAfterburner, float enginePower, boolean reversing) {
        return approach(current, computeAfterburnerTarget(hasAfterburner, enginePower, reversing), AFTERBURNER_STEP_PER_TICK);
    }

    /**
     * Aviation double-flash strobe cadence on a 1.5-second cycle: two crisp 70ms flashes.
     */
    public static boolean isStrobeLit(double timeSeconds) {
        double phase = ((timeSeconds % 1.5) + 1.5) % 1.5;
        return (phase >= 0.0 && phase < 0.07) || (phase >= 0.16 && phase < 0.23);
    }

    /**
     * Transforms a local aircraft offset (Blockbench/IA axes: +Z forward, +Y up, +X port)
     * into world-space delta coordinates using yaw, pitch, and roll in degrees.
     * Matches VehicleEntityRenderer rotation order: Ry(-yaw) * Rx(pitch) * Rz(roll).
     */
    public static double[] localToWorldDelta(double lx, double ly, double lz, float yawDeg, float pitchDeg, float rollDeg) {
        double rollRad = Math.toRadians(rollDeg);
        double cr = Math.cos(rollRad);
        double sr = Math.sin(rollRad);
        double x1 = lx * cr - ly * sr;
        double y1 = lx * sr + ly * cr;
        double z1 = lz;

        double pitchRad = Math.toRadians(pitchDeg);
        double cp = Math.cos(pitchRad);
        double sp = Math.sin(pitchRad);
        double x2 = x1;
        double y2 = y1 * cp - z1 * sp;
        double z2 = y1 * sp + z1 * cp;

        double yawRad = Math.toRadians(-yawDeg);
        double cy = Math.cos(yawRad);
        double sy = Math.sin(yawRad);
        double x3 = x2 * cy + z2 * sy;
        double y3 = y2;
        double z3 = -x2 * sy + z2 * cy;

        return new double[]{x3, y3, z3};
    }
}
