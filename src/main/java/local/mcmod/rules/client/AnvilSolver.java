package local.mcmod.rules.client;

import java.util.Arrays;
import java.util.List;
import net.dries007.tfc.common.component.forge.ForgeRule;
import net.dries007.tfc.common.component.forge.ForgeStep;

public final class AnvilSolver {
    public static final int MAX_WORK = 150;
    private static final int STATES = MAX_WORK + 1;
    private static final int INF = 1_000_000;
    private static final int[][] DIST = new int[STATES][STATES];
    private static final ForgeStep[][] FIRST_STEP = new ForgeStep[STATES][STATES];

    static {
        var queue = new int[STATES];
        for (int start = 0; start < STATES; start++) {
            Arrays.fill(DIST[start], INF);
            DIST[start][start] = 0;
            int head = 0, tail = 0;
            queue[tail++] = start;
            while (head < tail) {
                int cur = queue[head++];
                int nextDist = DIST[start][cur] + 1;
                for (var step : ForgeStep.VALUES) {
                    int nxt = cur + step.step();
                    if (nxt < 0 || nxt > MAX_WORK) continue;
                    var first = cur == start ? step : FIRST_STEP[start][cur];
                    if (DIST[start][nxt] == INF) {
                        DIST[start][nxt] = nextDist;
                        FIRST_STEP[start][nxt] = first;
                        queue[tail++] = nxt;
                    } else if (DIST[start][nxt] == nextDist
                            && margin(start + first.step()) > margin(start + FIRST_STEP[start][nxt].step())) {
                        FIRST_STEP[start][nxt] = first;
                    }
                }
            }
        }
    }

    private AnvilSolver() {}

    public static ForgeStep solveNextStep(int work, boolean worked, List<ForgeStep> lastSteps, int target,
            List<ForgeRule> rules, int tolerance) {
        if (work < 0 || work > MAX_WORK || target < 0 || target > MAX_WORK) return null;
        tolerance = Math.clamp(tolerance, 0, MAX_WORK);
        int minEnd = Math.max(0, target - tolerance);
        int maxEnd = Math.min(MAX_WORK, target + tolerance);
        int n = lastSteps.size();
        ForgeStep s1 = n >= 1 ? lastSteps.get(n - 1) : null;
        ForgeStep s2 = n >= 2 ? lastSteps.get(n - 2) : null;
        boolean requirePositiveFirst = !worked && work == 0;
        var best = new Choice(work, target);

        // The anvil checks for completion only after a strike.
        for (var a : ForgeStep.VALUES) {
            if (requirePositiveFirst && a.step() < 0) continue;
            int end = work + a.step();
            if (end >= minEnd && end <= maxEnd && matchesAll(rules, a, s1, s2)) {
                best.offer(a, 1, end);
            }
        }
        if (best.step != null) return best.step;

        for (var a : ForgeStep.VALUES) {
            if (requirePositiveFirst && a.step() < 0) continue;
            int w1 = work + a.step();
            if (w1 < 0 || w1 > MAX_WORK) continue;
            for (var b : ForgeStep.VALUES) {
                int end = w1 + b.step();
                if (end >= minEnd && end <= maxEnd && matchesAll(rules, b, a, s1)) {
                    best.offer(a, 2, end);
                }
            }
        }
        if (best.step != null) return best.step;

        // For a longer finish, the final three strikes are c, b, a. Each preceding work value must stay in bounds.
        for (var a : ForgeStep.VALUES) {
            int offsetA = a.step();
            for (var b : ForgeStep.VALUES) {
                int offsetB = offsetA + b.step();
                for (var c : ForgeStep.VALUES) {
                    if (!matchesAll(rules, a, b, c)) continue;
                    int offsetC = offsetB + c.step();
                    int firstEnd = Math.max(minEnd, Math.max(offsetA, Math.max(offsetB, offsetC)));
                    int lastEnd = Math.min(maxEnd, MAX_WORK + Math.min(offsetA, Math.min(offsetB, offsetC)));
                    for (int end = firstEnd; end <= lastEnd; end++) {
                        int beforeC = end - offsetC;
                        int prefix = DIST[work][beforeC];
                        if (prefix >= INF) continue;
                        var first = prefix == 0 ? c : FIRST_STEP[work][beforeC];
                        if (requirePositiveFirst && first.step() < 0) continue;
                        best.offer(first, prefix + 3, end);
                    }
                }
            }
        }
        return best.step;
    }

    private static boolean matchesAll(List<ForgeRule> rules, ForgeStep last, ForgeStep secondLast, ForgeStep thirdLast) {
        for (var rule : rules) {
            if (!rule.matches(last, secondLast, thirdLast)) return false;
        }
        return true;
    }

    private static int margin(int work) {
        return Math.min(work, MAX_WORK - work);
    }

    private static final class Choice {
        private final int work, target;
        private int cost = INF;
        private int error = INF;
        private int endMargin = -1;
        private int firstMargin = -1;
        private ForgeStep step;

        private Choice(int work, int target) {
            this.work = work;
            this.target = target;
        }

        private void offer(ForgeStep first, int steps, int end) {
            if (steps > cost) return;
            int distance = Math.abs(end - target);
            int finishMargin = margin(end);
            int nextMargin = margin(work + first.step());
            if (steps == cost && (distance > error || (distance == error
                    && (finishMargin < endMargin || (finishMargin == endMargin && nextMargin <= firstMargin))))) return;
            cost = steps;
            error = distance;
            endMargin = finishMargin;
            firstMargin = nextMargin;
            step = first;
        }
    }
}
