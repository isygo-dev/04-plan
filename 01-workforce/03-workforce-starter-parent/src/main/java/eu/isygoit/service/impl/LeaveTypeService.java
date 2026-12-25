package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.LeaveType;
import eu.isygoit.repository.LeaveTypeRepository;
import eu.isygoit.service.ILeaveTypeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
@InjectRepository(value = LeaveTypeRepository.class)
public class LeaveTypeService extends CrudTenantService<Long, LeaveType, LeaveTypeRepository> implements ILeaveTypeService {
    private final LeaveTypeRepository leaveTypeRepository;
    public LeaveTypeService(LeaveTypeRepository repository) { this.leaveTypeRepository = repository; }
    @Override public LeaveType create(String tenant, LeaveType value) {
        if (value != null) {
            value.setId(null);
        }
        if (value == null || value.getName() == null || value.getName().isBlank()) throw new BadRequestException("Leave type name is required.");
        if (value.getCode() == null || value.getCode().isBlank()) value.setCode("LVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        if (value.getPaid() == null) value.setPaid(false);
        if (value.getActive() == null) value.setActive(true);
        return super.create(tenant, value);
    }
    @Override public LeaveType update(String tenant, LeaveType value) {
        if (value == null || value.getId() == null) throw new BadRequestException("Leave type id is required.");
        LeaveType current = leaveTypeRepository.findByTenantIgnoreCaseAndId(tenant, value.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Leave type not found."));
        if (value.getName() == null || value.getName().isBlank()) throw new BadRequestException("Leave type name is required.");
        current.setName(value.getName());
        current.setPaid(value.getPaid() == null ? false : value.getPaid());
        current.setActive(value.getActive() == null ? current.getActive() : value.getActive());
        return super.update(tenant, current);
    }
    @Override public void delete(String tenant, Long id) {
        LeaveType type = leaveTypeRepository.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Leave type not found."));
        type.setActive(false);
        super.update(tenant, type);
    }
    @Override public void deleteBatch(String tenant, List<LeaveType> types) {
        for (LeaveType type : types) delete(tenant, type.getId());
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<LeaveType> createBatch(String tenant, java.util.List<LeaveType> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<LeaveType> updateBatch(String tenant, java.util.List<LeaveType> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
