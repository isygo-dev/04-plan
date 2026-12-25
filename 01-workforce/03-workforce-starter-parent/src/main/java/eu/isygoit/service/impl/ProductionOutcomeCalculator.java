package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleProductionLineMetricDto;
import eu.isygoit.dto.data.ScheduleProductionOrderMetricDto;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.model.ScheduleProductionActualSnapshot;
import eu.isygoit.model.ScheduleProductionLineSnapshot;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import eu.isygoit.enums.TargetPeriod;

/**
 * Computes production KPIs and findings exclusively from the snapshot persisted with an imported schedule.
 */
final class ProductionOutcomeCalculator {

    record FindingDraft(String code, ScheduleFindingSeverity severity, String message,
                        String objectType, String objectId) {
    }

    record Outcome(long totalPlanned, long totalTarget, long totalOverproduction,
                   List<ScheduleProductionLineMetricDto> lines,
                   List<ScheduleProductionOrderMetricDto> orders, List<FindingDraft> findings) {
    }

    private record TargetWindow(LocalDate start, LocalDate endExclusive, long target) {
    }

    private ProductionOutcomeCalculator() {
    }

    static Outcome calculate(Schedule schedule, List<ScheduleProductionLineSnapshot> lineSnapshots,
                             List<ScheduleLineRun> runs, List<ScheduleOrderAllocation> allocations,
                             List<ScheduleProductionActualSnapshot> actuals) {
        Map<Long, List<ScheduleLineRun>> runsByLine = new HashMap<>();
        // A run whose shift already has an actual is counted through that actual only.
        java.util.Set<String> producedRunIds = actuals.stream()
                .filter(actual -> actual.getWorkDate() != null && actual.getShiftTemplateId() != null)
                .map(actual -> ProductionTaskIds.runId(actual.getLineId(), actual.getWorkDate(),
                        actual.getShiftTemplateId()))
                .collect(java.util.stream.Collectors.toSet());
        for (ScheduleLineRun run : runs) {
            if (run.getShiftTemplate() != null && producedRunIds.contains(ProductionTaskIds.runId(run.getLineId(),
                    run.getWorkDate(), run.getShiftTemplate().getId()))) {
                continue;
            }
            runsByLine.computeIfAbsent(run.getLineId(), key -> new ArrayList<>()).add(run);
        }
        Map<Long, List<ScheduleOrderAllocation>> ordersByLine = new HashMap<>();
        for (ScheduleOrderAllocation allocation : allocations) {
            ordersByLine.computeIfAbsent(allocation.getLineId(), key -> new ArrayList<>()).add(allocation);
        }
        List<ScheduleProductionLineSnapshot> orderedLines = lineSnapshots.stream()
                .sorted(Comparator.comparing(ScheduleProductionLineSnapshot::getLineCode,
                                Comparator.nullsLast(String::compareTo))
                        .thenComparing(ScheduleProductionLineSnapshot::getLineId))
                .toList();
        List<ScheduleProductionLineMetricDto> lineMetrics = new ArrayList<>();
        List<ScheduleProductionOrderMetricDto> orderMetrics = new ArrayList<>();
        List<FindingDraft> findingDrafts = new ArrayList<>();
        long totalPlanned = 0;
        long totalTarget = 0;
        long totalOverproduction = 0;

        for (ScheduleProductionLineSnapshot line : orderedLines) {
            List<ScheduleLineRun> lineRuns = runsByLine.getOrDefault(line.getLineId(), List.of());
            List<ScheduleOrderAllocation> lineOrders = ordersByLine.getOrDefault(line.getLineId(), List.of());
            long actual = actualQuantity(schedule, actuals, line.getLineId(),
                    schedule.getStartDate(), schedule.getEndDate().plusDays(1));
            long planned = add(sum(lineRuns.stream().map(run -> Objects.requireNonNullElse(
                    run.getPlannedQuantity(), 0L)).toList()), actual);
            long target = targetQuantity(schedule, line);
            long orderDemand = sum(lineOrders.stream().map(ScheduleOrderAllocation::getRequestedQuantity).toList());
            long overproduction = Math.max(0, planned - add(target, orderDemand));
            totalPlanned = add(totalPlanned, planned);
            totalTarget = add(totalTarget, target);
            totalOverproduction = add(totalOverproduction, overproduction);
            lineMetrics.add(new ScheduleProductionLineMetricDto(line.getLineId(), line.getLineCode(),
                    line.getLineName(), line.getOutputLabel(), line.getUnit(), line.getTargetPeriod(), target,
                    planned, overproduction));

            for (TargetWindow window : targetWindows(schedule, line)) {
                long periodPlanned = lineRuns.stream()
                        .filter(run -> !run.getWorkDate().isBefore(window.start())
                                && run.getWorkDate().isBefore(window.endExclusive()))
                        .map(run -> Objects.requireNonNullElse(run.getPlannedQuantity(), 0L))
                        .reduce(0L, ProductionOutcomeCalculator::add);
                periodPlanned = add(periodPlanned, actualQuantity(schedule, actuals, line.getLineId(),
                        window.start(), window.endExclusive()));
                if (periodPlanned < window.target()) {
                    findingDrafts.add(new FindingDraft("TARGET_NOT_MET", ScheduleFindingSeverity.WARNING,
                            "Production line " + lineLabel(line) + " planned " + periodPlanned + " of "
                                    + window.target() + " units for the period starting " + window.start() + ".",
                            "ProductionLine", line.getLineId() + ":" + window.start()));
                }
            }
            if (overproduction > 0) {
                findingDrafts.add(new FindingDraft("OVERPRODUCTION", ScheduleFindingSeverity.WARNING,
                        "Production line " + lineLabel(line) + " exceeds its scheduled target and order demand by "
                                + overproduction + " units.",
                        "ProductionLine", String.valueOf(line.getLineId())));
            }
            for (ScheduleOrderAllocation order : lineOrders) {
                long orderPlanned = Objects.requireNonNullElse(order.getPlannedQuantity(), 0L);
                long orderRequested = Objects.requireNonNullElse(order.getRequestedQuantity(), 0L);
                long lateDays = Objects.requireNonNullElse(order.getLateDays(), 0L);
                boolean late = lateDays > 0 || orderPlanned < orderRequested
                        && !order.getDueDate().isAfter(schedule.getEndDate());
                orderMetrics.add(new ScheduleProductionOrderMetricDto(order.getOrderId(), order.getOrderCode(),
                        order.getOrderReference(), line.getLineName(), order.getPriority(),
                        orderRequested, orderPlanned, order.getDueDate(),
                        order.getPlannedFinishDate(), lateDays, late));
                if (late) {
                    ScheduleFindingSeverity severity = "CRITICAL".equals(order.getPriority())
                            ? ScheduleFindingSeverity.BLOCKING : ScheduleFindingSeverity.WARNING;
                    findingDrafts.add(new FindingDraft("ORDER_LATE", severity,
                            "Production order " + orderLabel(order) + " is not fully planned on time ("
                                    + orderPlanned + " of " + orderRequested
                                    + " units; delay " + lateDays + " days).",
                            "ProductionOrder", String.valueOf(order.getOrderId())));
                }
            }
        }
        orderMetrics.sort(Comparator.comparing(ScheduleProductionOrderMetricDto::dueDate)
                .thenComparingInt(value -> priorityRank(value.priority()))
                .thenComparing(ScheduleProductionOrderMetricDto::orderId));
        return new Outcome(totalPlanned, totalTarget, totalOverproduction, List.copyOf(lineMetrics),
                List.copyOf(orderMetrics), List.copyOf(findingDrafts));
    }

    private static long targetQuantity(Schedule schedule, ScheduleProductionLineSnapshot line) {
        return targetWindows(schedule, line).stream().map(TargetWindow::target)
                .reduce(0L, ProductionOutcomeCalculator::add);
    }

    private static long actualQuantity(Schedule schedule, List<ScheduleProductionActualSnapshot> actuals,
                                       Long lineId, LocalDate from, LocalDate until) {
        return actuals.stream()
                .filter(actual -> Objects.equals(actual.getLineId(), lineId)
                        && actual.getWorkDate() != null
                        && !actual.getWorkDate().isBefore(from)
                        && actual.getWorkDate().isBefore(until)
                        && !actual.getWorkDate().isBefore(schedule.getStartDate())
                        && !actual.getWorkDate().isAfter(schedule.getEndDate()))
                .map(ScheduleProductionActualSnapshot::getProducedQuantity)
                .map(value -> Objects.requireNonNullElse(value, 0L))
                .reduce(0L, ProductionOutcomeCalculator::add);
    }

    private static List<TargetWindow> targetWindows(Schedule schedule, ScheduleProductionLineSnapshot line) {
        if (line.getTargetQuantity() == null || line.getTargetQuantity() < 1 || line.getTargetPeriod() == null) {
            return List.of();
        }
        TargetPeriod period;
        try {
            period = TargetPeriod.valueOf(line.getTargetPeriod());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("The schedule contains an unsupported APS target period.", exception);
        }
        int stepDays = period == TargetPeriod.WEEK ? 7 : 1;
        LocalDate first = period == TargetPeriod.WEEK
                ? schedule.getStartDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                : schedule.getStartDate();
        List<TargetWindow> windows = new ArrayList<>();
        for (LocalDate from = first; !from.isAfter(schedule.getEndDate()); from = from.plusDays(stepDays)) {
            LocalDate clippedFrom = from.isBefore(schedule.getStartDate()) ? schedule.getStartDate() : from;
            LocalDate until = from.plusDays(stepDays);
            LocalDate clippedUntil = until.isAfter(schedule.getEndDate().plusDays(1))
                    ? schedule.getEndDate().plusDays(1) : until;
            long days = ChronoUnit.DAYS.between(clippedFrom, clippedUntil);
            long target = (long) Math.ceil(line.getTargetQuantity() * (days / (double) stepDays));
            if (target > 0) {
                windows.add(new TargetWindow(clippedFrom, clippedUntil, target));
            }
        }
        return windows;
    }

    private static long sum(List<Long> values) {
        return values.stream().map(value -> Objects.requireNonNullElse(value, 0L))
                .reduce(0L, ProductionOutcomeCalculator::add);
    }

    private static long add(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            throw new IllegalStateException("Production metrics exceed the supported quantity range.", exception);
        }
    }

    private static String lineLabel(ScheduleProductionLineSnapshot line) {
        return line.getLineCode() == null || line.getLineCode().isBlank()
                ? Objects.toString(line.getLineName(), String.valueOf(line.getLineId()))
                : line.getLineCode();
    }

    private static String orderLabel(ScheduleOrderAllocation order) {
        return order.getOrderReference() == null || order.getOrderReference().isBlank()
                ? Objects.toString(order.getOrderCode(), String.valueOf(order.getOrderId()))
                : order.getOrderReference();
    }

    private static int priorityRank(String priority) {
        if (priority == null) {
            return Integer.MAX_VALUE;
        }
        return switch (priority) {
            case "CRITICAL" -> 0;
            case "HIGH" -> 1;
            case "NORMAL" -> 2;
            case "LOW" -> 3;
            default -> Integer.MAX_VALUE;
        };
    }
}
