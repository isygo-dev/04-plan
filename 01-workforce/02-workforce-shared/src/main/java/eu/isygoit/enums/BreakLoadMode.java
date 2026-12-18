package eu.isygoit.enums;

/**
 * How shift breaks count in the hour limits and fairness computed by the solver (Plan Core).
 */
public enum BreakLoadMode {
    /** Breaks are not modelled: the whole elapsed shift counts as load (historic behaviour). */
    IGNORE,
    /** Level 1: the load of a shift is its duration minus its breaks, counted on the day the shift starts. */
    NET_DURATION,
    /** Level 2: like level 1, and the worked time of a shift crossing midnight is split between the days it covers. */
    SPLIT_BY_PERIOD
}
