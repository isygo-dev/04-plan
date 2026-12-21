package eu.isygoit.service.impl;

import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.remote.aps.ApsProductionActual;
import eu.isygoit.remote.aps.ApsProductionLine;
import eu.isygoit.remote.aps.ApsProductionModel;
import eu.isygoit.remote.aps.ApsProductionOrder;
import eu.isygoit.remote.aps.ApsProductionPriority;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Allocates imported, machine-adjusted production quantities to APS orders in due-date and priority order.
 */
final class ProductionOrderAllocator {

    private ProductionOrderAllocator() {
    }

    static List<ScheduleOrderAllocation> allocate(String tenant, Schedule schedule, ApsProductionModel model,
                                                   List<ScheduleLineRun> runs) {
        Map<Long, ApsProductionLine> linesById = new HashMap<>();
        model.getLines().stream().filter(line -> line.getId() != null)
                .forEach(line -> linesById.put(line.getId(), line));
        Map<Long, List<ScheduleLineRun>> runsByLine = new HashMap<>();
        runs.forEach(run -> runsByLine.computeIfAbsent(run.getLineId(), key -> new ArrayList<>()).add(run));
        Comparator<ScheduleLineRun> runOrder = Comparator
                .comparing(ScheduleLineRun::getWorkDate)
                .thenComparing(run -> run.getShiftTemplate().getStartTime())
                .thenComparing(ScheduleLineRun::getSourceTaskId, Comparator.nullsLast(String::compareTo));
        runsByLine.values().forEach(lineRuns -> lineRuns.sort(runOrder));

        Map<Long, List<ApsProductionOrder>> ordersByLine = new HashMap<>();
        model.getOrders().stream()
                .filter(order -> order.getId() != null && order.getLine() != null
                        && order.getLine().getId() != null && order.getQuantity() != null
                        && order.getQuantity() > 0 && order.getDueDate() != null
                        && !order.getDueDate().isAfter(schedule.getEndDate()))
                .forEach(order -> ordersByLine.computeIfAbsent(order.getLine().getId(), key -> new ArrayList<>())
                        .add(order));

        List<ScheduleOrderAllocation> allocations = new ArrayList<>();
        for (Map.Entry<Long, List<ApsProductionOrder>> entry : ordersByLine.entrySet()) {
            ApsProductionLine line = linesById.get(entry.getKey());
            if (line == null) {
                continue;
            }
            List<ApsProductionOrder> orders = entry.getValue();
            orders.sort(Comparator.comparing(ApsProductionOrder::getDueDate)
                    .thenComparing((left, right) -> Integer.compare(
                            ProductionRequestBuilder.prizeWeight(right.getPriority()),
                            ProductionRequestBuilder.prizeWeight(left.getPriority())))
                    .thenComparing(ApsProductionOrder::getId));
            List<ScheduleLineRun> lineRuns = runsByLine.getOrDefault(entry.getKey(), List.of());
            List<ApsProductionActual> lineActuals = model.getActuals() == null ? List.of()
                    : model.getActuals().stream()
                    .filter(actual -> Objects.equals(actual.getLineId(), entry.getKey()))
                    .filter(actual -> actual.getWorkDate() != null
                            && !actual.getWorkDate().isAfter(schedule.getEndDate()))
                    .sorted(Comparator.comparing(ApsProductionActual::getWorkDate)
                            .thenComparing(ApsProductionActual::getShiftTemplateId,
                                    Comparator.nullsLast(Long::compareTo))
                            .thenComparing(ApsProductionActual::getId, Comparator.nullsLast(Long::compareTo)))
                    .toList();
            long totalQuantity = 0;
            for (ScheduleLineRun run : lineRuns) {
                try {
                    totalQuantity = Math.addExact(totalQuantity,
                            Objects.requireNonNullElse(run.getPlannedQuantity(), 0L));
                } catch (ArithmeticException exception) {
                    throw new IllegalArgumentException("The planned production quantity exceeds the supported range.",
                            exception);
                }
            }
            long consumedForecast = 0;
            long unallocatedActual = lineActuals.stream()
                    .map(ApsProductionActual::getProducedQuantity)
                    .filter(Objects::nonNull)
                    .mapToLong(Long::longValue)
                    .sum();
            boolean allocationBlocked = false;
            for (ApsProductionOrder order : orders) {
                long requested = order.getQuantity();
                long actualAllocated = Math.min(unallocatedActual, requested);
                unallocatedActual -= actualAllocated;
                long outstanding = requested - actualAllocated;
                long available = totalQuantity - consumedForecast;
                long minimumLot = order.getMinLotSize() == null || order.getMinLotSize() < 1
                        ? 1 : order.getMinLotSize();
                long forecastAllocated = 0;
                if (!allocationBlocked && available > 0 && outstanding > 0) {
                    if (available >= outstanding) {
                        forecastAllocated = outstanding;
                    } else if (Boolean.TRUE.equals(order.getSplitAllowed()) && available >= minimumLot) {
                        forecastAllocated = available;
                    } else {
                        allocationBlocked = true;
                    }
                }
                if (forecastAllocated > 0) {
                    consumedForecast += forecastAllocated;
                }
                long planned = actualAllocated + forecastAllocated;
                boolean complete = planned == requested;
                LocalDate finishDate = !complete ? null
                        : actualAllocated == requested
                        ? completionDateFromActuals(lineActuals, requested)
                        : completionDateFromRuns(lineRuns, consumedForecast);
                long lateDays = complete
                        ? Math.max(0, ChronoUnit.DAYS.between(order.getDueDate(), finishDate))
                        : order.getDueDate().isAfter(schedule.getEndDate()) ? 0
                        : Math.max(0, ChronoUnit.DAYS.between(order.getDueDate(), schedule.getEndDate()));
                allocations.add(ScheduleOrderAllocation.builder()
                        .tenant(tenant).schedule(schedule).orderId(order.getId())
                        .orderCode(order.getCode()).orderReference(order.getReference())
                        .projectId(order.getProject() == null ? null : order.getProject().getId())
                        .projectName(order.getProject() == null ? null : order.getProject().getName())
                        .lineId(line.getId()).lineCode(line.getCode()).lineName(line.getName())
                        .priority(effectivePriority(order, line).name())
                        .splitAllowed(order.getSplitAllowed()).minLotSize(order.getMinLotSize())
                        .requestedQuantity(requested).plannedQuantity(planned).dueDate(order.getDueDate())
                        .plannedFinishDate(finishDate).lateDays(lateDays).build());
            }
        }
        return allocations;
    }

    private static ApsProductionPriority effectivePriority(ApsProductionOrder order, ApsProductionLine line) {
        return order.getPriority() != null ? order.getPriority()
                : line.getProject() == null || line.getProject().getPriority() == null
                ? ApsProductionPriority.NORMAL : line.getProject().getPriority();
    }

    private static LocalDate completionDateFromRuns(List<ScheduleLineRun> runs, long requiredQuantity) {
        long produced = 0;
        for (ScheduleLineRun run : runs) {
            produced += Objects.requireNonNullElse(run.getPlannedQuantity(), 0L);
            if (produced >= requiredQuantity) {
                LocalDate endDate = run.getWorkDate();
                if (run.getShiftTemplate().getEndTime().compareTo(run.getShiftTemplate().getStartTime()) <= 0) {
                    endDate = endDate.plusDays(1);
                }
                return endDate;
            }
        }
        return null;
    }

    private static LocalDate completionDateFromActuals(List<ApsProductionActual> actuals, long requiredQuantity) {
        long produced = 0;
        for (ApsProductionActual actual : actuals) {
            produced += Objects.requireNonNullElse(actual.getProducedQuantity(), 0L);
            if (produced >= requiredQuantity) {
                return actual.getWorkDate();
            }
        }
        return null;
    }
}
