package eu.isygoit.service.impl;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Identifiers of the Plan Core tasks that represent production, and the tags derived from them. One class builds and
 * recognizes them so that the builder, the importer and the checks never disagree.
 * <ul>
 *   <li>run: {@code run-<lineId>-<yyyy-MM-dd>-<shiftTemplateId>} - a production line runs during a shift (optional task
 *   that holds the machine resources);</li>
 *   <li>operator: {@code lineop-<lineId>-<needIndex>-<yyyy-MM-dd>-<shiftTemplateId>-<ordinal>} - one operator of the
 *   run (optional task that holds an employee and a team).</li>
 *   <li>supervisor: {@code linesup-<lineId>-<yyyy-MM-dd>-<shiftTemplateId>} - the required supervisor of a run.</li>
 * </ul>
 * The run tag ({@link #runTag}) is the id of the run; its staff carry it too, which lets the generic
 * {@code same_presence} constraint select a run only together with all its staff. The line tag
 * ({@link #lineTag}) is carried by the runs only, so that production targets and campaign dependencies count runs.
 */
final class ProductionTaskIds {

    static final String RUN_PREFIX = "run-";
    static final String OPERATOR_PREFIX = "lineop-";
    static final String SUPERVISOR_PREFIX = "linesup-";
    /** Ids of the work-in-progress stocks of SEQUENTIAL dependencies: constraints, not materials. */
    static final String FLOW_PREFIX = "production-flow-";
    private static final Pattern OPERATOR_ID =
            Pattern.compile("^lineop-(\\d+)-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)-(\\d+)$");
    private static final Pattern SUPERVISOR_ID =
            Pattern.compile("^linesup-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");

    record OperatorTask(Long lineId, int needIndex, LocalDate workDate, Long shiftTemplateId, int ordinal) {
        String runId() {
            return ProductionTaskIds.runId(lineId, workDate, shiftTemplateId);
        }
    }

    static String supervisorId(Long lineId, LocalDate day, Long shiftTemplateId) {
        return SUPERVISOR_PREFIX + lineId + "-" + day + "-" + shiftTemplateId;
    }

    private ProductionTaskIds() {
    }

    static String runId(Long lineId, LocalDate day, Long shiftTemplateId) {
        return RUN_PREFIX + lineId + "-" + day + "-" + shiftTemplateId;
    }

    static String operatorId(Long lineId, int needIndex, LocalDate day, Long shiftTemplateId, int ordinal) {
        return OPERATOR_PREFIX + lineId + "-" + needIndex + "-" + day + "-" + shiftTemplateId + "-" + ordinal;
    }

    static boolean isSupervisor(String taskId) {
        return taskId != null && taskId.startsWith(SUPERVISOR_PREFIX);
    }

    /**
     * @return the tag shared by a run and its operators (equal to the id of the run)
     */
    static String runTag(Long lineId, LocalDate day, Long shiftTemplateId) {
        return runId(lineId, day, shiftTemplateId);
    }

    static String lineTag(Long lineId) {
        return "line-" + lineId;
    }

    /**
     * Carried by the runs of a line that yield the same quantity (setup time can differ between shift lengths), so
     * that a stock movement can count each run for what it really produces.
     */
    static String outputTag(Long lineId, long quantity) {
        return "output-" + lineId + "-" + quantity;
    }

    static String projectTag(Long projectId) {
        return "project-" + projectId;
    }

    static boolean isRun(String taskId) {
        return taskId != null && taskId.startsWith(RUN_PREFIX);
    }

    static boolean isOperator(String taskId) {
        return taskId != null && taskId.startsWith(OPERATOR_PREFIX);
    }

    static boolean isProduction(String taskId) {
        return isRun(taskId) || isOperator(taskId) || isSupervisor(taskId);
    }

    static SupervisorTask supervisorTask(String taskId) {
        if (taskId == null) {
            return null;
        }
        Matcher matcher = SUPERVISOR_ID.matcher(taskId);
        if (!matcher.matches()) {
            return null;
        }
        try {
            return new SupervisorTask(Long.valueOf(matcher.group(1)), LocalDate.parse(matcher.group(2)),
                    Long.valueOf(matcher.group(3)));
        } catch (NumberFormatException | DateTimeException exception) {
            return null;
        }
    }

    static OperatorTask operatorTask(String taskId) {
        if (taskId == null) {
            return null;
        }
        Matcher matcher = OPERATOR_ID.matcher(taskId);
        if (!matcher.matches()) {
            return null;
        }
        try {
            return new OperatorTask(Long.valueOf(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                    LocalDate.parse(matcher.group(3)), Long.valueOf(matcher.group(4)),
                    Integer.parseInt(matcher.group(5)));
        } catch (NumberFormatException | DateTimeException exception) {
            return null;
        }
    }

    record SupervisorTask(Long lineId, LocalDate workDate, Long shiftTemplateId) {
        String runId() {
            return ProductionTaskIds.runId(lineId, workDate, shiftTemplateId);
        }
    }

    /**
     * Role of the machine resource(s) of the need {@code needIndex} (1-based) on a run task.
     */
    static String machineRole(int needIndex) {
        return "machine-" + needIndex;
    }
}
