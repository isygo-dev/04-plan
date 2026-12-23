package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleCriticalPathDto;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.model.ShiftTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.dto.data.ProductionLineDto;

/**
 * Computes, after resolution, the critical path of each production order (G2-S2). Read-only: it never changes the
 * schedule. Only the precedence dependencies (SEQUENTIAL, QUANTITY, TEMPORAL) create a margin; SIMULTANEOUS and
 * CONDITIONAL links are not precedence and are ignored. The margin of a line is measured at line level from the span of
 * its runs: {@code latestFinish(upstream) = min(latestStart(downstream))} and
 * {@code latestStart(line) = latestFinish(line) - span(line)}, starting from the end of the due date for the order's
 * line. A line is critical when its margin is lower than one shift (slack in shifts, rounded down, is 0 or less).
 */
final class CriticalPathCalculator {

    private record Span(LocalDateTime start, LocalDateTime end, long shiftMinutes, String code, String name) {
    }

    private CriticalPathCalculator() {
    }

    static List<ScheduleCriticalPathDto> compute(List<ScheduleOrderAllocation> orders, List<ScheduleLineRun> runs,
                                                 List<ProductionLineDto> lines) {
        Map<Long, Span> spans = spans(runs);
        Map<Long, List<Long>> upstreamByLine = upstreamByLine(lines);
        List<ScheduleCriticalPathDto> result = new ArrayList<>();
        orders.stream().filter(order -> order.getOrderId() != null && order.getLineId() != null)
                .sorted(Comparator.comparing(ScheduleOrderAllocation::getDueDate,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ScheduleOrderAllocation::getOrderId))
                .forEach(order -> result.add(forOrder(order, spans, upstreamByLine)));
        return result;
    }

    private static ScheduleCriticalPathDto forOrder(ScheduleOrderAllocation order, Map<Long, Span> spans,
                                                    Map<Long, List<Long>> upstreamByLine) {
        boolean late = order.getLateDays() != null && order.getLateDays() > 0;
        Span own = spans.get(order.getLineId());
        if (own == null || order.getDueDate() == null) {
            return new ScheduleCriticalPathDto(order.getOrderId(), order.getOrderCode(), order.getLineId(),
                    order.getLineName(), order.getDueDate(), order.getPlannedFinishDate(), late, List.of());
        }
        // Lines on the way to the order: the order's line and everything upstream of it that has runs.
        Set<Long> reachable = new LinkedHashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(order.getLineId());
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (!reachable.add(current)) {
                continue;
            }
            upstreamByLine.getOrDefault(current, List.of()).stream()
                    .filter(spans::containsKey).forEach(stack::push);
        }
        // Backward pass in reverse topological order (downstream first).
        Map<Long, LocalDateTime> latestFinish = new HashMap<>();
        latestFinish.put(order.getLineId(), order.getDueDate().plusDays(1).atStartOfDay());
        List<Long> sorted = topological(reachable, upstreamByLine);
        for (int index = sorted.size() - 1; index >= 0; index--) {
            Long lineId = sorted.get(index);
            LocalDateTime finish = latestFinish.get(lineId);
            if (finish == null) {
                continue;
            }
            Span span = spans.get(lineId);
            LocalDateTime latestStart = finish.minus(Duration.between(span.start(), span.end()));
            for (Long upstream : upstreamByLine.getOrDefault(lineId, List.of())) {
                if (reachable.contains(upstream)) {
                    latestFinish.merge(upstream, latestStart, (left, right) -> left.isBefore(right) ? left : right);
                }
            }
        }
        List<ScheduleCriticalPathDto.Step> steps = new ArrayList<>();
        for (Long lineId : sorted) {
            LocalDateTime finish = latestFinish.get(lineId);
            Span span = spans.get(lineId);
            if (finish == null || span == null) {
                continue;
            }
            long slackMinutes = Duration.between(span.end(), finish).toMinutes();
            long slackShifts = Math.floorDiv(slackMinutes, Math.max(1, span.shiftMinutes()));
            steps.add(new ScheduleCriticalPathDto.Step(lineId, span.code(), span.name(), span.start(), span.end(),
                    slackShifts, slackShifts <= 0));
        }
        steps.sort(Comparator.comparing(ScheduleCriticalPathDto.Step::start)
                .thenComparing(ScheduleCriticalPathDto.Step::lineId));
        return new ScheduleCriticalPathDto(order.getOrderId(), order.getOrderCode(), order.getLineId(),
                own.name() == null ? order.getLineName() : own.name(), order.getDueDate(),
                order.getPlannedFinishDate(), late, steps);
    }

    /** Upstream lines first. Cycles cannot exist (APS refuses them); a cycle would only leave nodes out. */
    private static List<Long> topological(Set<Long> nodes, Map<Long, List<Long>> upstreamByLine) {
        Map<Long, Integer> pending = new HashMap<>();
        Map<Long, List<Long>> downstreams = new HashMap<>();
        for (Long node : nodes) {
            int count = 0;
            for (Long upstream : upstreamByLine.getOrDefault(node, List.of())) {
                if (nodes.contains(upstream)) {
                    count++;
                    downstreams.computeIfAbsent(upstream, ignored -> new ArrayList<>()).add(node);
                }
            }
            pending.put(node, count);
        }
        Deque<Long> ready = new ArrayDeque<>();
        nodes.stream().filter(node -> pending.get(node) == 0).forEach(ready::add);
        List<Long> sorted = new ArrayList<>();
        while (!ready.isEmpty()) {
            Long node = ready.remove();
            sorted.add(node);
            for (Long child : downstreams.getOrDefault(node, List.of())) {
                if (pending.merge(child, -1, Integer::sum) == 0) {
                    ready.add(child);
                }
            }
        }
        return sorted;
    }

    private static Map<Long, List<Long>> upstreamByLine(List<ProductionLineDto> lines) {
        Map<Long, List<Long>> result = new HashMap<>();
        if (lines == null) {
            return result;
        }
        for (ProductionLineDto line : lines) {
            if (line == null || line.getId() == null || line.getDependencies() == null) {
                continue;
            }
            for (LineDependencyDto dependency : line.getDependencies()) {
                if (dependency != null && dependency.getUpstreamLineId() != null && isPrecedence(dependency)) {
                    result.computeIfAbsent(line.getId(), ignored -> new ArrayList<>())
                            .add(dependency.getUpstreamLineId());
                }
            }
        }
        return result;
    }

    private static boolean isPrecedence(LineDependencyDto dependency) {
        LineDependencyType type = dependency.getType();
        return type == LineDependencyType.SEQUENTIAL || type == LineDependencyType.QUANTITY
                || type == LineDependencyType.TEMPORAL;
    }

    private static Map<Long, Span> spans(List<ScheduleLineRun> runs) {
        Map<Long, Span> spans = new HashMap<>();
        for (ScheduleLineRun run : runs) {
            ShiftTemplate shift = run.getShiftTemplate();
            if (run.getLineId() == null || run.getWorkDate() == null || shift == null
                    || shift.getStartTime() == null || shift.getEndTime() == null) {
                continue;
            }
            LocalDateTime start = run.getWorkDate().atTime(shift.getStartTime());
            LocalDateTime end = shift.getEndTime().isAfter(shift.getStartTime())
                    ? run.getWorkDate().atTime(shift.getEndTime())
                    : run.getWorkDate().plusDays(1).atTime(shift.getEndTime());
            long shiftMinutes = Math.max(1, Duration.between(start, end).toMinutes());
            spans.merge(run.getLineId(), new Span(start, end, shiftMinutes, run.getLineCode(), run.getLineName()),
                    (left, right) -> new Span(
                            left.start().isBefore(right.start()) ? left.start() : right.start(),
                            left.end().isAfter(right.end()) ? left.end() : right.end(),
                            Math.max(left.shiftMinutes(), right.shiftMinutes()), left.code(), left.name()));
        }
        return spans;
    }

}
