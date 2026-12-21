package eu.isygoit.remote.aps;

/**
 * Status of an APS customer order (copy of the APS contract). The orders of the snapshot are the open ones.
 */
public enum ApsProductionOrderStatus {
    PLANNED, IN_PROGRESS, DONE, CANCELLED
}
