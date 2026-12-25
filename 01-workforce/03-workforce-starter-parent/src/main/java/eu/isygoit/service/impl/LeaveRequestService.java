package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.*;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.LeaveRequestRepository;
import eu.isygoit.repository.LeaveTypeRepository;
import eu.isygoit.service.ILeaveRequestService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
@InjectRepository(value = LeaveRequestRepository.class)
public class LeaveRequestService extends CrudTenantService<Long, LeaveRequest, LeaveRequestRepository> implements ILeaveRequestService {
    private final LeaveRequestRepository requests;
    private final EmployeeRepository employees;
    private final LeaveTypeRepository leaveTypes;

    public LeaveRequestService(LeaveRequestRepository requests, EmployeeRepository employees, LeaveTypeRepository leaveTypes) {
        this.requests = requests; this.employees = employees; this.leaveTypes = leaveTypes;
    }
    @Override public LeaveRequest create(String tenant, LeaveRequest request) {
        if (request != null) {
            request.setId(null);
        }
        validate(tenant, request);
        request.setCode("LVR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        request.setStatus(LeaveRequestStatus.REQUESTED);
        request.setSubmittedAt(Instant.now());
        request.setHistory(new java.util.ArrayList<>());
        record(request, null, LeaveRequestStatus.REQUESTED, "Request submitted");
        return super.create(tenant, request);
    }
    @Override public LeaveRequest update(String tenant, LeaveRequest request) {
        if (request == null || request.getId() == null) throw new BadRequestException("Leave request id is required.");
        LeaveRequest current = requests.findByTenantIgnoreCaseAndId(tenant, request.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Leave request not found."));
        if (current.getStatus() != LeaveRequestStatus.REQUESTED)
            throw new BadRequestException("Only a requested leave can be edited; use a transition action for its status.");
        validate(tenant, request);
        current.setEmployee(request.getEmployee());
        current.setLeaveType(request.getLeaveType());
        current.setStartDate(request.getStartDate());
        current.setEndDate(request.getEndDate());
        current.setReason(request.getReason());
        return super.update(tenant, current);
    }
    private void validate(String tenant, LeaveRequest request) {
        if (request == null || request.getEmployee() == null || request.getEmployee().getId() == null
                || request.getLeaveType() == null || request.getLeaveType().getId() == null)
            throw new BadRequestException("Employee and leave type are required.");
        AvailabilityDateRules.validateRange(request.getStartDate(), request.getEndDate(), "Leave");
        request.setEmployee(employees.findByTenantIgnoreCaseAndId(tenant, request.getEmployee().getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant.")));
        request.setLeaveType(leaveTypes.findByTenantIgnoreCaseAndId(tenant, request.getLeaveType().getId())
                .filter(t -> Boolean.TRUE.equals(t.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected leave type is unavailable for this tenant.")));
    }
    @Override public LeaveRequest transition(String tenant, Long id, LeaveRequestStatus target, String comment) {
        LeaveRequest request = requests.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Leave request not found."));
        LeaveRequestTransitionPolicy.validate(request.getStatus(), target);
        LeaveRequestStatus from = request.getStatus();
        request.setStatus(target);
        record(request, from, target, comment);
        return requests.save(request);
    }
    private void record(LeaveRequest request, LeaveRequestStatus from, LeaveRequestStatus to, String comment) {
        String actor;
        try { actor = SecurityContextHolder.getContext().getAuthentication().getName(); }
        catch (RuntimeException ex) { actor = "system"; }
        if (actor == null || actor.isBlank() || "anonymousUser".equals(actor)) actor = "system";
        if (request.getHistory() == null) request.setHistory(new java.util.ArrayList<>());
        request.getHistory().add(LeaveTransition.builder().fromStatus(from).toStatus(to)
                .changedAt(Instant.now()).changedBy(actor).comment(comment).build());
    }
    @Override public void delete(String tenant, Long id) {
        LeaveRequest request = requests.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Leave request not found."));
        if (request.getStatus() != LeaveRequestStatus.REQUESTED)
            throw new BadRequestException("Leave request history is immutable and cannot be deleted.");
        transition(tenant, id, LeaveRequestStatus.CANCELLED, "Cancelled");
    }
    @Override public void deleteBatch(String tenant, List<LeaveRequest> values) {
        for (LeaveRequest value : values) delete(tenant, value.getId());
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<LeaveRequest> createBatch(String tenant, java.util.List<LeaveRequest> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<LeaveRequest> updateBatch(String tenant, java.util.List<LeaveRequest> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
