package eu.isygoit.dto.data;

/**
 * Plan Core tuning of one schedule. Enumerations travel as strings (profile: FAST_FEASIBLE, BALANCED,
 * OPTIMAL_QUALITY; feasibilityMode: AUTO, FORCE_FEASIBLE, FORCE_OPTIMIZE; lexicographicMode: AUTO, WEIGHTED,
 * SEQUENTIAL). A {@code null} component keeps the stored value on update. The defaults are deliberately generous:
 * the user tunes the calculation, the application only proposes sensible values.
 */
public record ScheduleSolverSettingsDto(Integer numWorkers, Boolean deterministic, String profile,
                                        String feasibilityMode, Double gapTolerance, Integer maxConflicts,
                                        Boolean logSearch, Boolean keepIncumbentOnStop,
                                        Boolean explainInfeasibility, Integer explainTimeSeconds,
                                        Boolean fallbackToTimefold, Integer objectiveScale,
                                        String lexicographicMode) {
    public static final int DEFAULT_WORKERS = 8;
    public static final int MAX_WORKERS = 32;
    public static final int DEFAULT_TIME_SECONDS = 300;
    public static final int DEFAULT_PRODUCTION_TIME_SECONDS = 900;
}
