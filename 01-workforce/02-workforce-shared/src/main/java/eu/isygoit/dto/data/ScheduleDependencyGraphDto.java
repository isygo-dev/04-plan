package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleDependencyGraphDto(List<Node> nodes, List<Edge> edges) {
    public ScheduleDependencyGraphDto {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        edges = edges == null ? List.of() : List.copyOf(edges);
    }

    public record Node(Long lineId, String lineCode, String lineName, Long projectId, String projectName,
                       String projectColor, int depth, boolean hasRuns, boolean blocked,
                       Long targetQuantity, Long plannedQuantity, Long actualQuantity, String unit) {
    }

    public record Edge(Long upstreamLineId, Long downstreamLineId, String type, String label, boolean violated,
                       boolean conditional, boolean conditionSatisfied) {
        public Edge(Long upstreamLineId, Long downstreamLineId, String type, String label, boolean violated) {
            this(upstreamLineId, downstreamLineId, type, label, violated,
                    "CONDITIONAL".equals(type), false);
        }
    }
}
