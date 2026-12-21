package eu.isygoit.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Cycle detection on the dependency graph of production lines. Pure logic, no persistence.
 */
final class LineDependencyGraph {

    private LineDependencyGraph() {
    }

    /**
     * Looks for a dependency cycle that goes through {@code start}.
     *
     * @param upstreams for every line id, the ids of the lines it depends on (missing key = no dependency)
     * @param names     the display name of every line id (the id itself is shown when a name is missing)
     * @param start     the line being saved
     * @return the cycle as a list of names that begins and ends with {@code start}, for example
     * {@code [A4, A2, A4]}, or empty when there is none
     */
    static Optional<List<String>> findCycle(Map<Long, ? extends Collection<Long>> upstreams,
                                            Map<Long, String> names, Long start) {
        List<Long> path = new ArrayList<>();
        path.add(start);
        Set<Long> visited = new HashSet<>();
        visited.add(start);
        if (!visit(start, start, upstreams, visited, path)) {
            return Optional.empty();
        }
        List<String> cycle = new ArrayList<>();
        for (Long id : path) {
            cycle.add(names.getOrDefault(id, String.valueOf(id)));
        }
        return Optional.of(cycle);
    }

    private static boolean visit(Long node, Long start, Map<Long, ? extends Collection<Long>> upstreams,
                                 Set<Long> visited, List<Long> path) {
        Collection<Long> next = upstreams.get(node);
        if (next == null) {
            return false;
        }
        for (Long upstream : next) {
            if (upstream.equals(start)) {
                path.add(start);
                return true;
            }
            if (visited.add(upstream)) {
                path.add(upstream);
                if (visit(upstream, start, upstreams, visited, path)) {
                    return true;
                }
                path.remove(path.size() - 1);
            }
        }
        return false;
    }
}
