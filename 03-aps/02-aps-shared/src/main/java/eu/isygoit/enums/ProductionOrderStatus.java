package eu.isygoit.enums;

/**
 * Life cycle of a customer order. An order is "open" (planned by the scheduler) while it is {@code PLANNED} or
 * {@code IN_PROGRESS}.
 */
public enum ProductionOrderStatus {
    PLANNED, IN_PROGRESS, DONE, CANCELLED;

    /**
     * @return true when the order still has to be produced
     */
    public boolean isOpen() {
        return this == PLANNED || this == IN_PROGRESS;
    }
}
