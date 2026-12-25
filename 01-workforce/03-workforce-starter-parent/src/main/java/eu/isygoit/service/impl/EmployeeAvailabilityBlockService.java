package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import eu.isygoit.repository.EmployeeAvailabilityBlockRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.service.IEmployeeAvailabilityBlockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@InjectRepository(value = EmployeeAvailabilityBlockRepository.class)
public class EmployeeAvailabilityBlockService extends CrudTenantService<Long, EmployeeAvailabilityBlock, EmployeeAvailabilityBlockRepository>
        implements IEmployeeAvailabilityBlockService {
    private final EmployeeAvailabilityBlockRepository blockRepository;
    private final EmployeeRepository employeeRepository;
    public EmployeeAvailabilityBlockService(EmployeeAvailabilityBlockRepository blockRepository, EmployeeRepository employeeRepository) {
        this.blockRepository = blockRepository;
        this.employeeRepository = employeeRepository;
    }
    @Override public EmployeeAvailabilityBlock create(String tenant, EmployeeAvailabilityBlock value) {
        if (value != null) {
            value.setId(null);
        }
        validate(tenant, value); return super.create(tenant, value);
    }
    @Override public EmployeeAvailabilityBlock update(String tenant, EmployeeAvailabilityBlock value) {
        if (value == null || value.getId() == null) throw new BadRequestException("Availability block id is required.");
        blockRepository.findByTenantIgnoreCaseAndId(tenant, value.getId()).orElseThrow(() -> new ObjectNotFoundException("Availability block not found."));
        validate(tenant, value); return super.update(tenant, value);
    }
    private void validate(String tenant, EmployeeAvailabilityBlock value) {
        if (value == null || value.getEmployee() == null || value.getEmployee().getId() == null || value.getKind() == null)
            throw new BadRequestException("Employee and availability kind are required.");
        if (value.getMandatory() == null) value.setMandatory(false);
        AvailabilityDateRules.validateRange(value.getStartsAt(), value.getEndsAt(), "Availability block");
        value.setEmployee(employeeRepository.findByTenantIgnoreCaseAndId(tenant, value.getEmployee().getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant.")));
        if (value.getKind() == eu.isygoit.enums.AvailabilityKind.AVAILABLE && Boolean.TRUE.equals(value.getMandatory()))
            throw new BadRequestException("Only an unavailable block can be mandatory.");
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeAvailabilityBlock> createBatch(String tenant, java.util.List<EmployeeAvailabilityBlock> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeAvailabilityBlock> updateBatch(String tenant, java.util.List<EmployeeAvailabilityBlock> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<EmployeeAvailabilityBlock> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
