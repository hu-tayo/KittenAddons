package dev.kittenaddons;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class BloodRushRoute {
    record Gap(int first, int second) {
        Gap {
            if (first > second) {
                int swap = first;
                first = second;
                second = swap;
            }
        }
    }

    private BloodRushRoute() {}

    static boolean complete(Set<Integer> rooms, Set<Integer> scanned) {
        return !rooms.isEmpty() && scanned.containsAll(rooms);
    }

    static Set<Gap> shortest(int entrance, int blood, Set<Gap> links) {
        return shortest(entrance, blood, links, Set.of());
    }

    static Set<Gap> shortest(int entrance, int blood, Set<Gap> links, Set<Gap> withinRoom) {
        if (entrance < 0 || blood < 0 || entrance == blood) return Set.of();
        var queue = new ArrayDeque<Integer>();
        var previous = new HashMap<Integer, Gap>();
        var distance = new HashMap<Integer, Integer>();
        queue.add(entrance);
        previous.put(entrance, null);
        distance.put(entrance, 0);
        while (!queue.isEmpty()) {
            int cell = queue.remove();
            for (Gap gap : links) {
                int next = gap.first() == cell ? gap.second() : gap.second() == cell ? gap.first() : -1;
                if (next < 0) continue;
                boolean sameRoom = withinRoom.contains(gap);
                int cost = distance.get(cell) + (sameRoom ? 0 : 1);
                if (cost < distance.getOrDefault(next, Integer.MAX_VALUE)) {
                    previous.put(next, gap);
                    distance.put(next, cost);
                    if (sameRoom) queue.addFirst(next);
                    else queue.addLast(next);
                }
            }
        }
        return previous.containsKey(blood) ? path(entrance, blood, previous) : Set.of();
    }

    private static Set<Gap> path(int entrance, int cell, Map<Integer, Gap> previous) {
        var path = new LinkedHashSet<Gap>();
        while (cell != entrance) {
            Gap gap = previous.get(cell);
            path.add(gap);
            cell = gap.first() == cell ? gap.second() : gap.first();
        }
        return path;
    }
}
