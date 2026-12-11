package eu.isygoit.service.impl;

import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.exception.BadRequestException;

final class LeaveRequestTransitionPolicy {
    private LeaveRequestTransitionPolicy() {}

    static void validate(LeaveRequestStatus current, LeaveRequestStatus target) {
        if (current != LeaveRequestStatus.REQUESTED || target == null
                || !(target == LeaveRequestStatus.APPROVED || target == LeaveRequestStatus.REJECTED
                || target == LeaveRequestStatus.CANCELLED)) {
            throw new BadRequestException("Only REQUESTED leave can transition to APPROVED, REJECTED, or CANCELLED.");
        }
    }
}
