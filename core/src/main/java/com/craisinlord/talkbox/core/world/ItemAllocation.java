package com.craisinlord.talkbox.core.world;

import java.util.Optional;

public final class ItemAllocation {
    private ItemAllocation() {}

    public static Optional<int[][]> solve(int[] needed, int[] available, boolean[][] matches) {
        int[][] taken = new int[needed.length][available.length];
        int[] free = available.clone();
        for (int take = 0; take < needed.length; take++) {
            int missing = needed[take];
            while (missing > 0) {
                int moved = claim(take, missing, free, matches, taken, new boolean[available.length]);
                if (moved == 0) {
                    return Optional.empty();
                }
                missing -= moved;
            }
        }
        return Optional.of(taken);
    }

    private static int claim(int take, int wanted, int[] free, boolean[][] matches, int[][] taken, boolean[] visited) {
        for (int slot = 0; slot < free.length; slot++) {
            if (!visited[slot] && matches[take][slot] && free[slot] > 0) {
                int moved = Math.min(wanted, free[slot]);
                free[slot] -= moved;
                taken[take][slot] += moved;
                return moved;
            }
        }
        for (int slot = 0; slot < free.length; slot++) {
            if (visited[slot] || !matches[take][slot]) {
                continue;
            }
            visited[slot] = true;
            for (int other = 0; other < taken.length; other++) {
                if (other == take || taken[other][slot] == 0) {
                    continue;
                }
                int moved = claim(other, Math.min(wanted, taken[other][slot]), free, matches, taken, visited);
                if (moved > 0) {
                    taken[other][slot] -= moved;
                    taken[take][slot] += moved;
                    return moved;
                }
            }
        }
        return 0;
    }
}
