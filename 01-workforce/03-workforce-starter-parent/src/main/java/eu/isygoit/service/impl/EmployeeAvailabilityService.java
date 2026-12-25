package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.repository.EmployeeAvailabilityRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.service.IEmployeeAvailabilityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@InjectRepository(value = EmployeeAvailabilityRepository.class)
public class EmployeeAvailabilityService extends CrudTenantService<Long, EmployeeAvailability, EmployeeAvailabilityRepository>
        implements IEmployeeAvailabilityService {
    private final EmployeeAvailabilityRepository availabilityRepository;
    private final EmployeeRepository employeeRepository;

    public EmployeeAvailabilityService(EmployeeAvailabilityRepository availabilityRepository, EmployeeRepository employeeRepository) {
        this.availabilityRepository = availabilityRepository;
        this.employeeRepository = employeeRepository;
    }

    @Override public EmployeeAvailability create(String tenant, EmployeeAvailability value) {
        if (value != null) {
            value.setId(null);
        }
        validate(tenant, value, null);
        return super.create(tenant, value);
    }

    @Override public EmployeeAvailability update(String tenant, EmployeeAvailability value) {
        if (value == null || value.getId() == null) throw new BadRequestException("Availability id is required.");
        availabilityRepository.findByTenantIgnoreCaseAndId(tenant, value.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Availability not found."));
        validate(tenant, value, value.getId());
        return super.update(tenant, value);
    }

    private void validate(String tenant, EmployeeAvailability value, Long ignoredId) {
        if (value == null || value.getEmployee() == null || value.getEmployee().getId() == null
                || value.getDayOfWeek() == null || value.getDayOfWeek() < 1 || value.getDayOfWeek() > 7
                || value.getKind() == null) throw new BadRequestException("Employee, weekday (1-7), and availability kind are required.");
        if (value.getMandatory() == null) value.setMandatory(false);
        AvailabilityDateRules.validateRange(value.getStartTime(), value.getEndTime());
        AvailabilityDateRules.validatePeriod(value.getValidFrom(), value.getValidTo(), "Availability");
        value.setEmployee(employeeRepository.findByTenantIgnoreCaseAndId(tenant, value.getEmployee().getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant.")));
        if (value.getKind() == eu.isygoit.enums.AvailabilityKind.AVAILABLE && Boolean.TRUE.equals(value.getMandatory()))
            throw new BadRequestException("Preferred availability cannot be a mandatory constraint.");
        boolean overlaps = availabilityRepository.findByTenantIgnoreCase(tenant).stream()
                .filter(existing -> !java.util.Objects.equals(existing.getId(), ignoredId))
                .filter(existing -> existing.getEmployee() != null
                        && java.util.Objects.equals(existing.getEmployee().getId(), value.getEmployee().getId()))
                .filter(existing -> java.util.Objects.equals(existing.getDayOfWeek(), value.getDayOfWeek()))
                .filter(existing -> !(value.getValidTo() != null && existing.getValidFrom() != null
                        && existing.getValidFrom().isAfter(value.getValidTo())))
                .filter(existing -> !(existing.getValidTo() != null && value.getValidFrom() != null
                        && value.getValidFrom().isAfter(existing.getValidTo())))
                .anyMatch(existing -> value.getStartTime().isBefore(existing.getEndTime())
                        && existing.getStartTime().isBefore(value.getEndTime()));
        if (overlaps) throw new BadRequestException("The employee already has an overlapping weekly availability in this period.");
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeAvailability> createBatch(String tenant, java.util.List<EmployeeAvailability> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeAvailability> updateBatch(String tenant, java.util.List<EmployeeAvailability> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<EmployeeAvailability> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
