import dev.echodebug.Heuristics;
import java.util.ArrayDeque;

/** Flood-fills light like the game does (open space), then runs the orphan rule over it. */
public class HeuristicsTest {
    static final int N = 40;
    static final int[][] D = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

    static void flood(int[][][] light, int x, int y, int z, int level) {
        ArrayDeque<int[]> q = new ArrayDeque<>();
        if (level > light[x][y][z]) { light[x][y][z] = level; q.add(new int[]{x, y, z}); }
        while (!q.isEmpty()) {
            int[] p = q.poll();
            int next = light[p[0]][p[1]][p[2]] - 1;
            for (int[] d : D) {
                int a = p[0] + d[0], b = p[1] + d[1], c = p[2] + d[2];
                if (a < 0 || b < 0 || c < 0 || a >= N || b >= N || c >= N || light[a][b][c] >= next) continue;
                light[a][b][c] = next;
                q.add(new int[]{a, b, c});
            }
        }
    }

    static int orphans(int[][][] light, int[][][] emission) {
        int count = 0;
        for (int x = 1; x < N - 1; x++) for (int y = 1; y < N - 1; y++) for (int z = 1; z < N - 1; z++) {
            int best = 0;
            for (int[] d : D) best = Math.max(best, light[x + d[0]][y + d[1]][z + d[2]]);
            if (Heuristics.isOrphanLight(light[x][y][z], emission[x][y][z], best)) count++;
        }
        return count;
    }

    static void check(String name, int got, int want) {
        System.out.println((got == want ? "PASS " : "FAIL ") + name + " got=" + got + " want=" + want);
        if (got != want) System.exit(1);
    }

    public static void main(String[] args) {
        int[][][] light = new int[N][N][N], emission = new int[N][N][N];
        check("dark world", orphans(light, emission), 0);

        flood(light, 10, 10, 10, 14); emission[10][10][10] = 14;
        flood(light, 18, 10, 10, 15); emission[18][10][10] = 15;
        flood(light, 12, 12, 12, 7);  emission[12][12][12] = 7;
        check("all sources visible", orphans(light, emission), 0);

        emission[10][10][10] = 0;
        check("one torch hidden", orphans(light, emission), 1);

        emission[18][10][10] = 0;
        check("two sources hidden", orphans(light, emission), 2);

        check("empty chunk score", Heuristics.score(0, 0, 0, 0), 0);
        check("score caps", Heuristics.score(100, 100, 100, 100), 58);
        check("3 hidden lights hit default", Heuristics.score(3, 0, 0, 0), 9);
    }
}
