package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Include moons/submoons in their enclosing system, without looping on malformed datapack trees. */
public final class ChartHierarchy {
    private ChartHierarchy() {}

    public static Set<String> members(List<StarMapBody> bodies, String focus) {
        var children = new HashMap<String, List<String>>();
        for (var body : bodies) children.computeIfAbsent(body.parent(), ignored -> new ArrayList<>()).add(body.name());
        var result = new HashSet<String>();
        var pending = new ArrayDeque<String>();
        pending.add(focus);
        while (!pending.isEmpty()) {
            String name = pending.removeFirst();
            if (result.add(name)) pending.addAll(children.getOrDefault(name, List.of()));
        }
        return Set.copyOf(result);
    }
}
