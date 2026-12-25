package eu.isygoit.enums;

/**
 * How a downstream production line depends on an upstream line.
 * <ul>
 *   <li>{@code SEQUENTIAL}: flow - the downstream line never starts more than the upstream line has finished. With a
 *   {@code shiftOffset}, or with {@code workforce.planning.sequential-dependency-campaign}, it is also a campaign:
 *   all the upstream production ends before the downstream line starts;</li>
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
