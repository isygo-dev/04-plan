package eu.isygoit.service;
import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.model.LeaveRequest;
public interface ILeaveRequestService extends ICrudTenantServiceOperations<Long, LeaveRequest> {
    LeaveRequest transition(String tenant, Long id, LeaveRequestStatus target, String comment);
}
