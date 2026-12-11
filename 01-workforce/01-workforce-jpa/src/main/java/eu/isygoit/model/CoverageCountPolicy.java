package eu.isygoit.model;

public final class CoverageCountPolicy {
    private CoverageCountPolicy() {
    }

    public static void validate(Integer minimum, Integer target, Integer maximum) {
        if (minimum == null || target == null || maximum == null
                || minimum < 0 || target < minimum || maximum < target) {
            throw new IllegalArgumentException("Coverage counts must satisfy 0 <= minimum <= target <= maximum.");
        }
    }
}
