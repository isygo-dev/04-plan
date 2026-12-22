package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleDependencyGraphDto(List<Node> nodes, List<Edge> edges) {
    public ScheduleDependencyGraphDto {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        edges = edges == null ? List.of() : List.copyOf(edges);
    }

    public record Node(Long lineId, String lineCode, String lineName, Long projectId, String projectName,
                       String projectColor, int depth, boolean hasRuns, boolean blocked) {
    }

    public record Edge(Long upstreamLineId, Long downstreamLineId, String type, String label, boolean violated) {
    }
}
