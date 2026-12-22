package eu.isygoit.dto.data;

import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;

/**
 * Generation options of a schedule. The break options are optional: {@code null} keeps the current value (or the
 * default when the schedule has none yet).
 *
 * @param breakLoadMode             how breaks count in the solver hour limits (levels 1 and 2)
 * @param breakCoveragePolicy       what happens to machine coverage during breaks (level 3)
 * @param breakStaggerWindowMinutes half-width of the window in which breaks can be moved (STAGGER)
 * @param breakMinPresentPercent    share of a machine's operators that must stay present during breaks
 */
public record ScheduleOptionsDto(String engine, Integer maxTimeSeconds, Long seed, Boolean allowUncoveredNeeds,
                                 BreakLoadMode breakLoadMode, BreakCoveragePolicy breakCoveragePolicy,
                                 Integer breakStaggerWindowMinutes, Integer breakMinPresentPercent,
                                 Long optimizationProfileId, Boolean rollingWindowsEnabled) {

    /** Options without changing whether rolling windows are enabled. */
    public ScheduleOptionsDto(String engine, Integer maxTimeSeconds, Long seed, Boolean allowUncoveredNeeds,
                              BreakLoadMode breakLoadMode, BreakCoveragePolicy breakCoveragePolicy,
                              Integer breakStaggerWindowMinutes, Integer breakMinPresentPercent,
                              Long optimizationProfileId) {
        this(engine, maxTimeSeconds, seed, allowUncoveredNeeds, breakLoadMode, breakCoveragePolicy,
                breakStaggerWindowMinutes, breakMinPresentPercent, optimizationProfileId, null);
    }

    /** Options without a profile change; the current profile remains selected. */
    public ScheduleOptionsDto(String engine, Integer maxTimeSeconds, Long seed, Boolean allowUncoveredNeeds,
                              BreakLoadMode breakLoadMode, BreakCoveragePolicy breakCoveragePolicy,
                              Integer breakStaggerWindowMinutes, Integer breakMinPresentPercent) {
        this(engine, maxTimeSeconds, seed, allowUncoveredNeeds, breakLoadMode, breakCoveragePolicy,
                breakStaggerWindowMinutes, breakMinPresentPercent, null, null);
    }

    /** Options without break settings (they are left unchanged). */
    public ScheduleOptionsDto(String engine, Integer maxTimeSeconds, Long seed, Boolean allowUncoveredNeeds) {
        this(engine, maxTimeSeconds, seed, allowUncoveredNeeds, null, null, null, null, null, null);
    }
}
