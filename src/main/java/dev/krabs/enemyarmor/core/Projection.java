package dev.krabs.enemyarmor.core;

/** World-to-screen math using Minecraft's yaw/pitch convention (yaw 0 = +Z, positive pitch = down). */
public final class Projection {
    private Projection() { }

    public static double[] forward(double yawDeg, double pitchDeg) {
        double y = Math.toRadians(yawDeg), p = Math.toRadians(pitchDeg);
        return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
    }

    /** dx/dy/dz are relative to the camera. Returns GUI coordinates, or null if behind the camera. */
    public static double[] toScreen(double dx, double dy, double dz, double yawDeg, double pitchDeg,
                                    double verticalFovDeg, int width, int height) {
        double[] f = forward(yawDeg, pitchDeg);
        double y = Math.toRadians(yawDeg);
        double rx = -Math.cos(y), rz = -Math.sin(y);
        // up = right x forward
        double ux = -rz * f[1], uy = rz * f[0] - rx * f[2], uz = rx * f[1];
        double depth = dx * f[0] + dy * f[1] + dz * f[2];
        if (depth < 0.1) return null;
        double focal = (height / 2.0) / Math.tan(Math.toRadians(verticalFovDeg) / 2);
        return new double[] {
            width / 2.0 + (dx * rx + dz * rz) / depth * focal,
            height / 2.0 - (dx * ux + dy * uy + dz * uz) / depth * focal};
    }

    /** Angle in degrees between where the camera looks and the direction to a point. */
    public static double angleTo(double dx, double dy, double dz, double yawDeg, double pitchDeg) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) return 0;
        double[] f = forward(yawDeg, pitchDeg);
        double cos = (dx * f[0] + dy * f[1] + dz * f[2]) / len;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cos))));
    }
}
