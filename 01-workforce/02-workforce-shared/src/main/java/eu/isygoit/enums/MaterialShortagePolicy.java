package eu.isygoit.enums;

/**
 * How a scenario treats a material shortage (G4-S2): {@code HARD} keeps the stock balance as a strict constraint (the
 * published schedule's behaviour), {@code SOFT} lets a run proceed with a penalty, {@code IGNORED} drops the stock
 * balance constraints.
 */
public enum MaterialShortagePolicy {
    HARD, SOFT, IGNORED
}
