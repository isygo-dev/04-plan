package eu.isygoit.enums;

/**
 * How a downstream production line depends on an upstream line.
 * <ul>
 *   <li>{@code SEQUENTIAL}: campaign - all the production of the upstream line ends before the downstream line starts
 *   (optionally after {@code shiftOffset} shifts);</li>
 *   <li>{@code SIMULTANEOUS}: the downstream line runs in a shift only if the upstream line runs in the same shift;</li>
 *   <li>{@code QUANTITY}: the downstream line runs once the upstream line produced {@code quantityThreshold} units;</li>
 *   <li>{@code TEMPORAL}: the downstream line runs in a shift only if the upstream line ran {@code shiftOffset} shifts
 *   earlier;</li>
 *   <li>{@code CONDITIONAL}: the downstream line is blocked while {@code conditionSatisfied} is false.</li>
 * </ul>
 * Several dependencies on the same downstream line must all hold (logical AND).
 */
public enum LineDependencyType {
    SEQUENTIAL, SIMULTANEOUS, QUANTITY, TEMPORAL, CONDITIONAL
}
