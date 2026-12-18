package eu.isygoit.enums;

/**
 * What happens to machine coverage while operators are on break (level 3).
 */
public enum BreakCoveragePolicy {
    /** The machine stops during breaks: no coverage is expected at that time (historic behaviour). */
    MACHINE_STOPS,
    /** Breaks stay where the shift puts them; periods where too few operators are present are reported as warnings. */
    REPORT_WARNING,
    /** Same check, but the gaps prevent the schedule from being validated. */
    REPORT_BLOCKING,
    /** Breaks are staggered inside a flexible window so that enough operators stay at the machine; remaining gaps are warnings. */
    STAGGER
}
