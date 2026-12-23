package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleStabilityReportDto;
import eu.isygoit.model.Employee;
import eu.isygoit.model.ScheduleAssignment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Before/after comparison of a reoptimization (G9-S3). The baseline is a compact text snapshot of the assignments taken
 * when the reoptimization is submitted, one line per assignment:
 * {@code fixed<TAB>taskId<TAB>employee<TAB>machine<TAB>date<TAB>shift}. Assignments are grouped by task: a task is
 * "kept" when its set of (employee, machine, date, shift) is unchanged, "moved" otherwise.
 */
final class ReoptimizationStability {

    /** Above this size the baseline is not stored (the report is then unavailable). */
    static final int MAX_BASELINE_LENGTH = 900_000;
    private static final String FIELD = "\t";
    private static final String LINE = "\n";

    private ReoptimizationStability() {
    }

    /**
     * @param fixedAssignmentIds assignments that must not move in this reoptimization
     * @return the snapshot, or {@code null} when it would exceed {@link #MAX_BASELINE_LENGTH}
     */
    static String encode(List<ScheduleAssignment> assignments, Set<Long> fixedAssignmentIds,
                         Function<Employee, String> employeeLabel) {
        StringBuilder baseline = new StringBuilder();
        for (ScheduleAssignment assignment : assignments) {
            if (assignment.getSourceTaskId() == null || assignment.getEmployee() == null) {
                continue;
            }
            baseline.append(fixedAssignmentIds.contains(assignment.getId()) ? '1' : '0').append(FIELD)
                    .append(clean(assignment.getSourceTaskId())).append(FIELD)
                    .append(clean(employeeLabel.apply(assignment.getEmployee()))).append(FIELD)
                    .append(clean(assignment.getMachine() == null ? "" : assignment.getMachine().getName()))
                    .append(FIELD).append(assignment.getWorkDate()).append(FIELD)
                    .append(clean(assignment.getShiftTemplate() == null ? "" : assignment.getShiftTemplate().getName()))
                    .append(LINE);
            if (baseline.length() > MAX_BASELINE_LENGTH) {
                return null;
            }
        }
        return baseline.toString();
    }

    static ScheduleStabilityReportDto report(String baseline, List<ScheduleAssignment> current,
                                             Function<Employee, String> employeeLabel) {
        if (baseline == null || baseline.isBlank()) {
            return ScheduleStabilityReportDto.unavailable();
        }
        Map<String, Set<String>> before = new HashMap<>();
        Set<String> fixedTasks = new HashSet<>();
        for (String line : baseline.split(LINE)) {
            String[] fields = line.split(FIELD, -1);
            if (fields.length < 6) {
                continue;
            }
            before.computeIfAbsent(fields[1], ignored -> new TreeSet<>())
                    .add(summary(fields[2], fields[3], fields[4], fields[5]));
            if ("1".equals(fields[0])) {
                fixedTasks.add(fields[1]);
            }
        }
        Map<String, Set<String>> after = new HashMap<>();
        for (ScheduleAssignment assignment : current) {
            if (assignment.getSourceTaskId() == null || assignment.getEmployee() == null) {
                continue;
            }
            after.computeIfAbsent(assignment.getSourceTaskId(), ignored -> new TreeSet<>()).add(summary(
                    clean(employeeLabel.apply(assignment.getEmployee())),
                    clean(assignment.getMachine() == null ? "" : assignment.getMachine().getName()),
                    String.valueOf(assignment.getWorkDate()),
                    clean(assignment.getShiftTemplate() == null ? "" : assignment.getShiftTemplate().getName())));
        }
        Set<String> tasks = new TreeSet<>(before.keySet());
        tasks.addAll(after.keySet());
        List<ScheduleStabilityReportDto.Move> moves = new ArrayList<>();
        int kept = 0;
        int outside = 0;
        for (String task : tasks) {
            Set<String> was = before.getOrDefault(task, Set.of());
            Set<String> now = after.getOrDefault(task, Set.of());
            if (Objects.equals(was, now)) {
                kept++;
                continue;
            }
            String reason = was.isEmpty() ? "ADDED" : now.isEmpty() ? "REMOVED"
                    : fixedTasks.contains(task) ? "OUTSIDE_SCOPE_CHANGED" : "REOPTIMIZED_IN_SCOPE";
            if ("OUTSIDE_SCOPE_CHANGED".equals(reason)) {
                outside++;
            }
            moves.add(new ScheduleStabilityReportDto.Move(task, String.join(" ; ", was), String.join(" ; ", now),
                    reason));
        }
        moves.sort(Comparator.comparing(ScheduleStabilityReportDto.Move::reason).thenComparing(
                ScheduleStabilityReportDto.Move::taskId));
        return new ScheduleStabilityReportDto(true, kept, moves.size(), outside, moves);
    }

    private static String summary(String employee, String machine, String date, String shift) {
        return employee + (machine.isBlank() ? "" : " · " + machine) + " · " + date
                + (shift.isBlank() ? "" : " · " + shift);
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }
}
