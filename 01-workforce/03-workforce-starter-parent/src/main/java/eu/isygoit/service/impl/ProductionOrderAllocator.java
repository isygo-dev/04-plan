package eu.isygoit.service.impl;

import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.enums.ProductionPriority;

/**
 * Allocates imported, machine-adjusted production quantities to APS orders in due-date and priority order.
 */
final class ProductionOrderAllocator {

    private ProductionOrderAllocator() {
    }

    static List<ScheduleOrderAllocation> allocate(String tenant, Schedule schedule, ProductionModelDto model,
                                                   List<ScheduleLineRun> runs,
                                                  eu.isygoit.config.WorkforcePlanningProperties.PriorityValues runPrize) {
        Map<Long, ProductionLineDto> linesById = new HashMap<>();
        model.getLines().stream().filter(line -> line.getId() != null)
                .forEach(line -> linesById.put(line.getId(), line));
        Map<Long, List<ScheduleLineRun>> runsByLine = new HashMap<>();
        runs.forEach(run -> runsByLine.computeIfAbsent(run.getLineId(), key -> new ArrayList<>()).add(run));
        Comparator<ScheduleLineRun> runOrder = Comparator
                .comparing(ScheduleLineRun::getWorkDate)
                .thenComparing(run -> run.getShiftTemplate().getStartTime())
                .thenComparing(ScheduleLineRun::getSourceTaskId, Comparator.nullsLast(String::compareTo));
        runsByLine.values().forEach(lineRuns -> lineRuns.sort(runOrder));

        Map<Long, List<ProductionOrderDto>> ordersByLine = new HashMap<>();
        model.getOrders().stream()
                .filter(order -> order.getId() != null && order.getLine() != null
                        && order.getLine().getId() != null && order.getQuantity() != null
                        && order.getQuantity() > 0 && order.getDueDate() != null
                        && (!order.getDueDate().isAfter(schedule.getEndDate())
                        || linesById.containsKey(order.getLine().getId())
                        && !ProductionRequestBuilder.hasPeriodicTarget(linesById.get(order.getLine().getId()))))
                .forEach(order -> ordersByLine.computeIfAbsent(order.getLine().getId(), key -> new ArrayList<>())
                        .add(order));

        List<ScheduleOrderAllocation> allocations = new ArrayList<>();
        for (Map.Entry<Long, List<ProductionOrderDto>> entry : ordersByLine.entrySet()) {
            ProductionLineDto line = linesById.get(entry.getKey());
            if (line == null) {
                continue;
            }
            List<ProductionOrderDto> orders = entry.getValue();
            orders.sort(Comparator.comparing(ProductionOrderDto::getDueDate)
                    .thenComparing((left, right) -> Integer.compare(
                            runPrize.of(right.getPriority()),
                            runPrize.of(left.getPriority())))
                    .thenComparing(ProductionOrderDto::getId));
            List<ScheduleLineRun> allLineRuns = runsByLine.getOrDefault(entry.getKey(), List.of());
            List<ProductionActualDto> lineActuals = model.getActuals() == null ? List.of()
                    : model.getActuals().stream()
                    .filter(actual -> Objects.equals(actual.getLineId(), entry.getKey()))
                    .filter(actual -> actual.getWorkDate() != null
                            && !actual.getWorkDate().isAfter(schedule.getEndDate()))
                    .sorted(Comparator.comparing(ProductionActualDto::getWorkDate)
                            .thenComparing(ProductionActualDto::getShiftTemplateId,
                                    Comparator.nullsLast(Long::compareTo))
                            .thenComparing(ProductionActualDto::getId, Comparator.nullsLast(Long::compareTo)))
                    .toList();
            // A run whose shift already has an actual is counted through that actual only.
            java.util.Set<String> producedRunIds = ProductionRequestBuilder.producedRunIds(model);
            List<ScheduleLineRun> lineRuns = allLineRuns.stream()
                    .filter(run -> !producedRunIds.contains(ProductionTaskIds.runId(run.getLineId(),
                            run.getWorkDate(), run.getShiftTemplate().getId())))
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
                    .map(ProductionActualDto::getProducedQuantity)
                    .filter(Objects::nonNull)
                    .mapToLong(Long::longValue)
                    .sum();
            boolean allocationBlocked = false;
            for (ProductionOrderDto order : orders) {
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

    private static ProductionPriority effectivePriority(ProductionOrderDto order, ProductionLineDto line) {
        return order.getPriority() != null ? order.getPriority()
                : line.getProject() == null || line.getProject().getPriority() == null
                ? ProductionPriority.NORMAL : line.getProject().getPriority();
    }

    private static LocalDate completionDateFromRuns(List<ScheduleLineRun> runs, long requiredQuantity) {
        long produced = 0;
        for (ScheduleLineRun run : runs) {
            produced += Objects.requireNonNullElse(run.getPlannedQuantity(), 0L);
            if (produced >= requiredQuantity) {
                // A night shift belongs to its work date, as in the solver deadlines and the actuals.
                return run.getWorkDate();
            }
        }
        return null;
    }

    private static LocalDate completionDateFromActuals(List<ProductionActualDto> actuals, long requiredQuantity) {
        long produced = 0;
        for (ProductionActualDto actual : actuals) {
            produced += Objects.requireNonNullElse(actual.getProducedQuantity(), 0L);
            if (produced >= requiredQuantity) {
                return actual.getWorkDate();
            }
        }
        return null;
    }
}
