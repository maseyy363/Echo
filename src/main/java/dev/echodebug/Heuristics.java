package dev.echodebug;

/** Detection rules with no Minecraft dependency, so they can be tested on their own. */
public final class Heuristics {
    private Heuristics() {}

    /**
     * In a consistent light field every lit position either emits that light itself or
     * has a brighter neighbour it got the light from. A position with neither means the
     * block data we were sent does not match the light data we were sent.
     */
    public static boolean isOrphanLight(int light, int emission, int brightestNeighbour) {
        return light > 0 && emission < light && brightestNeighbour <= light;
    }

    /** Each signal is capped so that one noisy signal cannot dominate the score. */
    public static int score(int orphanLights, int rotatedDeepslate, int manMade, int storage) {
        return Math.min(orphanLights, 5) * 3
            + Math.min(rotatedDeepslate, 6) * 2
            + Math.min(manMade, 5) * 3
            + Math.min(storage, 8) * 2;
    }
}
