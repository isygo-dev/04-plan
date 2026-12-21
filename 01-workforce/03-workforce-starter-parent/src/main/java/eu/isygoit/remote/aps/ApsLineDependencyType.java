package eu.isygoit.remote.aps;

/**
 * Kind of dependency between two APS lines (copy of the APS contract): campaign ({@code SEQUENTIAL}), same shift
 * ({@code SIMULTANEOUS}), cumulated quantity ({@code QUANTITY}), delayed by shifts ({@code TEMPORAL}), blocked until a
 * condition holds ({@code CONDITIONAL}).
 */
public enum ApsLineDependencyType {
    SEQUENTIAL, SIMULTANEOUS, QUANTITY, TEMPORAL, CONDITIONAL
}
