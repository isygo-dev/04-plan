package eu.isygoit.service.impl;

import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.LineMachineNeedDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.request.Task;
import eu.isygoit.dto.response.SolveResult;
import eu.isygoit.enums.IEnumSolverStatus;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.CoverageSkillNeed;
import eu.isygoit.model.Employee;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.ScheduleLineRun;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Explains an imported production result: how complete the optimization was and, for every line that misses a daily
 * target, the most likely cause. Messages are "@key|arg0|..." so that the UI translates them.
 */
final class ProductionResultDiagnostics {

    static final Set<String> CODES = Set.of("RESULT_SUMMARY", "RESULT_PARTIAL_OPTIMIZATION", "RESULT_NOT_PROVEN_OPTIMAL",
            "NO_PRODUCTION_DAY", "SHORTFALL_NO_SLOT", "SHORTFALL_CAPACITY", "SHORTFALL_MACHINE_POOL",
            "SHORTFALL_UPSTREAM", "SHORTFALL_NOT_SELECTED", "SHORTAGE_MACHINE", "SHORTAGE_STAFF", "RESULT_FAILED");

    private static final String PREFIX = "@schedule.production.diagnostic.";
    private static final int MAX_DATES = 7;

    private ProductionResultDiagnostics() {
    }

    static List<ProductionOutcomeCalculator.FindingDraft> analyze(Schedule schedule, ProductionModelDto model,
                                                                  Collection<Task> submittedTasks,
                                                                  List<ScheduleLineRun> runs, SolveResult result) {
        List<ProductionOutcomeCalculator.FindingDraft> findings = new ArrayList<>();
        solverFinding(schedule, result, findings);

        // What the solver was allowed to plan: line -> day -> candidate runs.
        Map<Long, Map<LocalDate, List<Task>>> candidates = new HashMap<>();
        Set<LocalDate> productionDays = new TreeSet<>();
        for (Task task : submittedTasks) {
            if (!ProductionTaskIds.isRun(task.id())) {
                continue;
            }
            LocalDate day = LocalDate.parse(String.valueOf(task.attributes().get("workDate")));
            productionDays.add(day);
            candidates.computeIfAbsent(number(task.attributes().get("lineId")), key -> new HashMap<>())
                    .computeIfAbsent(day, key -> new ArrayList<>()).add(task);
        }
        List<String> closedDays = schedule.getStartDate().datesUntil(schedule.getEndDate().plusDays(1))
                .filter(day -> !productionDays.contains(day)).map(LocalDate::toString).toList();
        if (!closedDays.isEmpty()) {
            findings.add(new ProductionOutcomeCalculator.FindingDraft("NO_PRODUCTION_DAY", ScheduleFindingSeverity.INFO,
                    message("noProductionDay", closedDays.size(), dates(closedDays)),
                    "Schedule", String.valueOf(schedule.getId())));
        }

        Map<Long, Map<LocalDate, Long>> planned = new HashMap<>();
        runs.forEach(run -> planned.computeIfAbsent(run.getLineId(), key -> new HashMap<>())
                .merge(run.getWorkDate(), Objects.requireNonNullElse(run.getPlannedQuantity(), 0L), Long::sum));
        if (model.getActuals() != null) {
            for (ProductionActualDto actual : model.getActuals()) {
                if (actual.getLineId() != null && actual.getWorkDate() != null && actual.getProducedQuantity() != null) {
                    planned.computeIfAbsent(actual.getLineId(), key -> new HashMap<>())
                            .merge(actual.getWorkDate(), actual.getProducedQuantity(), Long::sum);
                }
            }
        }

        // Only daily targets can be checked day by day.
        Map<Long, ProductionLineDto> lines = new TreeMap<>();
        model.getLines().stream()
                .filter(line -> Boolean.TRUE.equals(line.getActive()) && line.getId() != null
                        && Objects.equals(line.getSiteId(), schedule.getSite().getId())
                        && line.getTargetPeriod() == TargetPeriod.DAY && line.getTargetQuantity() != null
                        && line.getTargetQuantity() > 0)
                .forEach(line -> lines.put(line.getId(), line));
        Map<Long, List<LocalDate>> shortDays = new HashMap<>();
        lines.keySet().forEach(id -> shortDays.put(id, productionDays.stream()
                .filter(day -> planned.getOrDefault(id, Map.of()).getOrDefault(day, 0L)
                        < lines.get(id).getTargetQuantity())
                .toList()));

        Map<Long, Long> perRun = new HashMap<>();
        lines.keySet().forEach(id -> perRun.put(id, candidates.getOrDefault(id, Map.of()).values().stream()
                .flatMap(List::stream).mapToLong(task -> number(task.attributes().get("guaranteedQuantity")))
                .max().orElse(0L)));

        Map<String, Integer> linesByCause = new LinkedHashMap<>();
        int shortLines = 0;
        for (ProductionLineDto line : lines.values()) {
            List<LocalDate> missed = shortDays.get(line.getId());
            if (missed.isEmpty()) {
                continue;
            }
            shortLines++;
            Map<String, List<LocalDate>> daysByCause = new LinkedHashMap<>();
            Map<String, Object[]> details = new HashMap<>();
            for (LocalDate day : missed) {
                List<Task> possible = candidates.getOrDefault(line.getId(), Map.of()).getOrDefault(day, List.of());
                String cause;
                Object[] detail = {};
                if (possible.isEmpty()) {
                    cause = "SHORTFALL_NO_SLOT";
                } else if (possible.stream().mapToLong(task -> number(task.attributes().get("guaranteedQuantity")))
                        .sum() < line.getTargetQuantity()) {
                    cause = "SHORTFALL_CAPACITY";
                } else {
                    Object[] pool = saturatedPool(line, lines, perRun, possible);
                    Object[] upstream = pool == null ? shortUpstream(line, shortDays, day) : null;
                    cause = pool != null ? "SHORTFALL_MACHINE_POOL"
                            : upstream != null ? "SHORTFALL_UPSTREAM" : "SHORTFALL_NOT_SELECTED";
                    detail = pool != null ? pool : upstream != null ? upstream : detail;
                }
                daysByCause.computeIfAbsent(cause, key -> new ArrayList<>()).add(day);
                details.putIfAbsent(cause, detail);
            }
            daysByCause.forEach((cause, days) -> {
                linesByCause.merge(cause, 1, Integer::sum);
                long quantity = days.stream()
                        .mapToLong(day -> planned.getOrDefault(line.getId(), Map.of()).getOrDefault(day, 0L)).sum();
                long target = line.getTargetQuantity() * days.size();
                long run = perRun.get(line.getId());
                List<Object> args = new ArrayList<>(List.of(Objects.toString(line.getName(), line.getCode()),
                        days.size(), quantity, target, dates(days.stream().map(LocalDate::toString).toList()),
                        run, runsNeeded(line, run)));
                args.addAll(List.of(details.get(cause)));
                findings.add(new ProductionOutcomeCalculator.FindingDraft(cause, ScheduleFindingSeverity.WARNING,
                        message(key(cause), args.toArray()), "ProductionLine", String.valueOf(line.getId())));
            });
        }
        if (!lines.isEmpty()) {
            findings.add(new ProductionOutcomeCalculator.FindingDraft("RESULT_SUMMARY", ScheduleFindingSeverity.INFO,
                    message("summary", lines.size() - shortLines, lines.size(),
                            linesByCause.getOrDefault("SHORTFALL_MACHINE_POOL", 0),
                            linesByCause.getOrDefault("SHORTFALL_UPSTREAM", 0),
                            linesByCause.getOrDefault("SHORTFALL_CAPACITY", 0),
                            linesByCause.getOrDefault("SHORTFALL_NO_SLOT", 0),
                            linesByCause.getOrDefault("SHORTFALL_NOT_SELECTED", 0)),
                    "Schedule", String.valueOf(schedule.getId())));
        }
        return findings;
    }

    /** Explanation of a job that returned no usable result, with what the data alone shows to be missing. */
    static List<ProductionOutcomeCalculator.FindingDraft> failure(Schedule schedule, String status,
                                                                  ProductionModelDto model,
                                                                  List<MachineShiftRequirement> requirements,
                                                                  Collection<Employee> employees) {
        List<ProductionOutcomeCalculator.FindingDraft> findings = new ArrayList<>();
        findings.add(new ProductionOutcomeCalculator.FindingDraft("RESULT_FAILED", ScheduleFindingSeverity.BLOCKING,
                message("failed", status), "Schedule", String.valueOf(schedule.getId())));
        findings.addAll(shortages(schedule, model, requirements, employees));
        return findings;
    }

    /**
     * Machines and resources missing to reach every daily target once a day, from the data only (no solver result).
     * Figures are a minimum: an employee holding several skills is counted for each of them.
     */
    static List<ProductionOutcomeCalculator.FindingDraft> shortages(Schedule schedule, ProductionModelDto model,
                                                                    List<MachineShiftRequirement> requirements,
                                                                    Collection<Employee> employees) {
        Map<Long, MachineShiftRequirement> byMachine = new HashMap<>();
        Set<Long> shiftIds = new TreeSet<>();
        Map<Long, Long> shiftMinutes = new HashMap<>();
        for (MachineShiftRequirement requirement : requirements) {
            if (!Boolean.TRUE.equals(requirement.getActive()) || requirement.getMachine() == null
                    || requirement.getShiftTemplate() == null
                    || requirement.getEndDate() != null && requirement.getEndDate().isBefore(schedule.getStartDate())
                    || requirement.getStartDate() != null
                    && requirement.getStartDate().isAfter(schedule.getEndDate())) {
                continue;
            }
            byMachine.merge(requirement.getMachine().getId(), requirement,
                    (left, right) -> left.getOperatorCount() >= right.getOperatorCount() ? left : right);
            var shift = requirement.getShiftTemplate();
            shiftIds.add(shift.getId());
            long minutes = Duration.between(shift.getStartTime(), shift.getEndTime()).toMinutes();
            shiftMinutes.put(shift.getId(), minutes > 0 ? minutes : minutes + 24 * 60);
        }
        long shiftLength = shiftMinutes.values().stream().mapToLong(Long::longValue).min().orElse(0);
        if (shiftLength <= 0 || model.getLines() == null) {
            return List.of();
        }
        List<ProductionLineDto> lines = model.getLines().stream()
                .filter(line -> Boolean.TRUE.equals(line.getActive())
                        && Objects.equals(line.getSiteId(), schedule.getSite().getId())
                        && line.getTargetPeriod() == TargetPeriod.DAY && line.getTargetQuantity() != null
                        && line.getMachineNeeds() != null)
                .toList();

        Map<Set<Long>, Long> machineDemand = new LinkedHashMap<>();
        Map<Set<Long>, String> poolLabels = new HashMap<>();
        // skill id -> minimum level -> operator-shifts per day
        Map<Long, TreeMap<Integer, Long>> staffDemand = new TreeMap<>();
        Map<Long, String> skillNames = new HashMap<>();
        for (ProductionLineDto line : lines) {
            int setup = model.getSetupMatrixEntries() == null || line.getSetupClass() == null ? 0
                    : model.getSetupMatrixEntries().stream()
                    .filter(entry -> line.getSetupClass().equalsIgnoreCase(entry.getToClass())
                            && entry.getSetupMinutes() != null)
                    .mapToInt(entry -> entry.getSetupMinutes()).max().orElse(0);
            long perRun = ProductionRequestBuilder.guaranteedQuantity(line)
                    * Math.max(0, shiftLength - setup) / shiftLength;
            long runs = runsNeeded(line, perRun);
            for (LineMachineNeedDto need : line.getMachineNeeds()) {
                Set<Long> pool = pool(line, need);
                if (pool.isEmpty()) {
                    continue;
                }
                long machines = runs * Objects.requireNonNullElse(need.getMachineCount(), 1);
                machineDemand.merge(pool, machines, Long::sum);
                poolLabels.put(pool, need.getLabel());
                MachineShiftRequirement requirement = pool.stream().sorted().map(byMachine::get)
                        .filter(Objects::nonNull).findFirst().orElse(null);
                if (requirement == null || requirement.getSkillNeeds() == null) {
                    continue;
                }
                for (CoverageSkillNeed skill : requirement.getSkillNeeds()) {
                    skillNames.put(skill.getSkill().getId(), skill.getSkill().getName());
                    staffDemand.computeIfAbsent(skill.getSkill().getId(), key -> new TreeMap<>())
                            .merge(Objects.requireNonNullElse(skill.getMinimumLevel(), 1),
                                    machines * requirement.getOperatorCount(), Long::sum);
                }
            }
            if (line.getSupervisorSkillId() != null) {
                skillNames.putIfAbsent(line.getSupervisorSkillId(), line.getSupervisorSkillName());
                staffDemand.computeIfAbsent(line.getSupervisorSkillId(), key -> new TreeMap<>())
                        .merge(Objects.requireNonNullElse(line.getSupervisorMinLevel(), 1), runs, Long::sum);
            }
        }

        List<ProductionOutcomeCalculator.FindingDraft> findings = new ArrayList<>();
        machineDemand.forEach((pool, required) -> {
            long available = (long) pool.size() * shiftIds.size();
            if (required > available) {
                findings.add(new ProductionOutcomeCalculator.FindingDraft("SHORTAGE_MACHINE",
                        ScheduleFindingSeverity.WARNING,
                        message("shortageMachine", poolLabels.get(pool), required, available, pool.size(),
                                ceil(required - available, shiftIds.size())),
                        "Schedule", schedule.getId() + ":" + poolLabels.get(pool)));
            }
        });
        staffDemand.forEach((skillId, levels) -> {
            // The level with the largest gap: a need of a level can be filled by any higher level.
            long[] worst = {0, 0, 0, 0};
            long cumulated = 0;
            for (var entry : levels.descendingMap().entrySet()) {
                cumulated += entry.getValue();
                long supply = employees.stream()
                        .filter(employee -> employee.getSkills().stream().anyMatch(assignment ->
                                assignment.getSkill() != null && skillId.equals(assignment.getSkill().getId())
                                        && Objects.requireNonNullElse(assignment.getLevel(), 1) >= entry.getKey()))
                        .count();
                if (cumulated - supply > worst[0]) {
                    worst = new long[]{cumulated - supply, entry.getKey(), cumulated, supply};
                }
            }
            if (worst[0] > 0) {
                findings.add(new ProductionOutcomeCalculator.FindingDraft("SHORTAGE_STAFF",
                        ScheduleFindingSeverity.WARNING,
                        message("shortageStaff", skillNames.get(skillId), worst[1], worst[2], worst[3], worst[0]),
                        "Schedule", schedule.getId() + ":" + skillId));
            }
        });
        return findings;
    }

    private static long ceil(long value, long divisor) {
        return divisor <= 0 ? value : (value + divisor - 1) / divisor;
    }

    private static void solverFinding(Schedule schedule, SolveResult result,
                                      List<ProductionOutcomeCalculator.FindingDraft> findings) {
        if (result.status() == IEnumSolverStatus.Types.OPTIMAL || result.metrics() == null
                || result.metrics().search() == null) {
            return;
        }
        int solved = result.metrics().search().tiersSolved();
        int total = result.metrics().tiers() == null ? 0 : result.metrics().tiers().size();
        long seconds = result.metrics().solveMillis() / 1000;
        boolean partial = solved < total;
        findings.add(new ProductionOutcomeCalculator.FindingDraft(
                partial ? "RESULT_PARTIAL_OPTIMIZATION" : "RESULT_NOT_PROVEN_OPTIMAL",
                partial ? ScheduleFindingSeverity.WARNING : ScheduleFindingSeverity.INFO,
                message(partial ? "partialOptimization" : "notProvenOptimal", solved, total, seconds,
                        Objects.requireNonNullElse(schedule.getMaxTimeSeconds(), 0)),
                "Schedule", String.valueOf(schedule.getId())));
    }

    /**
     * @return {need label, runs required per day, runs available per day} of the first machine pool of the line that
     * is too small for all the lines sharing it, or null
     */
    private static Object[] saturatedPool(ProductionLineDto line, Map<Long, ProductionLineDto> lines,
                                          Map<Long, Long> perRun, List<Task> possible) {
        if (line.getMachineNeeds() == null) {
            return null;
        }
        long shifts = possible.stream().map(task -> task.attributes().get("shiftTemplateId")).distinct().count();
        for (LineMachineNeedDto need : line.getMachineNeeds()) {
            Set<Long> pool = pool(line, need);
            if (pool.isEmpty()) {
                continue;
            }
            long required = 0;
            for (ProductionLineDto other : lines.values()) {
                if (other.getMachineNeeds() == null) {
                    continue;
                }
                for (LineMachineNeedDto otherNeed : other.getMachineNeeds()) {
                    if (pool.equals(pool(other, otherNeed))) {
                        required += runsNeeded(other, perRun.get(other.getId()))
                                * Objects.requireNonNullElse(otherNeed.getMachineCount(), 1);
                    }
                }
            }
            if (required > pool.size() * shifts) {
                long available = pool.size() * shifts;
                return new Object[]{need.getLabel(), required, available, ceil(required - available, shifts)};
            }
        }
        return null;
    }

    private static Set<Long> pool(ProductionLineDto line, LineMachineNeedDto need) {
        return line.getNeedMachines() == null ? Set.of() : line.getNeedMachines().stream()
                .filter(machine -> Objects.equals(machine.getNeedLabel(), need.getLabel()))
                .map(LineNeedMachineDto::getMachineId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** @return {name of an upstream line that was already short on or before that day}, or null */
    private static Object[] shortUpstream(ProductionLineDto line, Map<Long, List<LocalDate>> shortDays,
                                          LocalDate day) {
        if (line.getDependencies() == null) {
            return null;
        }
        return line.getDependencies().stream()
                .filter(dependency -> shortDays.getOrDefault(dependency.getUpstreamLineId(), List.of()).stream()
                        .anyMatch(value -> !value.isAfter(day)))
                .map(LineDependencyDto::getUpstreamLineName).filter(Objects::nonNull)
                .sorted(Comparator.naturalOrder()).findFirst()
                .map(name -> new Object[]{name}).orElse(null);
    }

    private static long runsNeeded(ProductionLineDto line, long perRun) {
        return perRun <= 0 ? 0 : (line.getTargetQuantity() + perRun - 1) / perRun;
    }

    private static String key(String code) {
        return switch (code) {
            case "SHORTFALL_NO_SLOT" -> "noSlot";
            case "SHORTFALL_CAPACITY" -> "capacity";
            case "SHORTFALL_MACHINE_POOL" -> "machinePool";
            case "SHORTFALL_UPSTREAM" -> "upstream";
            default -> "notSelected";
        };
    }

    private static String dates(List<String> values) {
        String shown = String.join(", ", values.subList(0, Math.min(MAX_DATES, values.size())));
        return values.size() > MAX_DATES ? shown + ", ..." : shown;
    }

    private static String message(String key, Object... args) {
        StringBuilder value = new StringBuilder(PREFIX).append(key).append(".message");
        for (Object arg : args) {
            value.append('|').append(String.valueOf(arg).replace('|', '/'));
        }
        return value.length() > 1000 ? value.substring(0, 1000) : value.toString();
    }

    private static long number(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }
}
