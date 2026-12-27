package eu.isygoit.config;

import eu.isygoit.enums.ProductionPriority;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Calculation parameters of the Workforce planning engine ({@code workforce.planning.*}). The builders, the verifier
 * and the services read the same instance. The defaults are the values used when nothing is configured.
 */
@Data
@ConfigurationProperties(prefix = "workforce.planning")
public class WorkforcePlanningProperties {

    /** Longest schedule solved in one request; longer ones use rolling windows. */
    private int maxHorizonDaysWithoutWindows = 28;
    /** Length of one rolling window, in days. */
    private int rollingWindowDays = 7;
    /** Days shared by two consecutive rolling windows (at least 1, lower than the window length). */
    private int rollingOverlapDays = 2;
    /** Assignments starting within this delay are locked during a reoptimization. */
    private int frozenHorizonHours = 48;
    /** Number of past calculations kept for each schedule; the oldest are forgotten first. */
    private int calculationHistorySize = 20;
    /** Break stagger window used when neither the schedule nor its rule set defines one. */
    private int defaultBreakStaggerWindowMinutes = 30;
    /** Minimum presence during breaks used when neither the schedule nor its rule set defines one. */
    private int defaultBreakMinPresentPercent = 50;

    /** Added to the relaxation priority of order constraints so that they are relaxed after periodic targets. */
    private int orderRelaxationPriorityOffset = 100;
    /** Value of one produced unit, by priority. */
    private PriorityValues runPrize = new PriorityValues(8, 4, 2, 1, 2);
    /** Relaxation priority by priority: the higher, the later the constraint is relaxed. */
    private PriorityValues relaxationPriority = new PriorityValues(5, 3, 1, 0, 1);

    private int productionValueObjectiveWeight = 1;
    private int machinePreferenceWeight = 1;
    private int preferenceObjectiveWeight = 1;
    private int loadBalanceObjectiveWeight = 1;
    private int stabilityObjectiveWeight = 1;
    private int stabilityStartDeviationWeight = 1;
    private int stabilityResourceChangeWeight = 20;

    /** Relaxation penalty of a scenario that does not give one. */
    private int scenarioRelaxationPenaltyWeight = 1000;
    /** Multiplier on the task count giving the capacity of an "infinite capacity" what-if machine. */
    private int whatIfMachineDemandHeadroom = 100;
    /** Penalty weight of a material shortage in a "soft materials" what-if. */
    private int whatIfSoftMaterialWeight = 1000;

    /**
     * When true, the contractual weekly minimum is a hard constraint: one employee who cannot reach it (leave, not
     * enough demand) makes the whole schedule infeasible. When false it is an objective and a validation warning.
     */
    private boolean contractMinimumHoursStrict = false;
    /** Penalty weight of one missing minute under the contractual minimum (non strict mode). */
    private int contractMinimumHoursWeight = 1;
    /** Lexicographic tier of the contractual minimum objective (non strict mode). */
    private int contractMinimumHoursTier = 1;

    /**
     * A SEQUENTIAL line dependency always means that the downstream line cannot start more than the upstream line has
     * finished. When true it is also a campaign: every upstream run ends before the first downstream run starts.
     * A dependency with a shift offset is always handled as a campaign, which carries the lag.
     */
    private boolean sequentialDependencyCampaign = false;

    private double fullTimeWeeklyHours = 35.0;
    private double bottleneckUtilizationPercent = 90.0;
    private int qualificationExpiryAlertDays = 30;

    /** One value per production priority; {@code unspecified} applies when no priority is set. */
    @Data
    public static class PriorityValues {
        private int critical;
        private int high;
        private int normal;
        private int low;
        private int unspecified;

        public PriorityValues() {
        }

        public PriorityValues(int critical, int high, int normal, int low, int unspecified) {
            this.critical = critical;
            this.high = high;
            this.normal = normal;
            this.low = low;
            this.unspecified = unspecified;
        }

        public int of(ProductionPriority priority) {
            if (priority == null) {
                return unspecified;
            }
            return switch (priority) {
                case CRITICAL -> critical;
                case HIGH -> high;
                case NORMAL -> normal;
                case LOW -> low;
            };
        }
    }
}
