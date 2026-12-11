package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeePreference;
import eu.isygoit.repository.EmployeePreferenceRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.service.IEmployeePreferenceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional
@InjectRepository(value = EmployeePreferenceRepository.class)
public class EmployeePreferenceService extends CrudTenantService<Long, EmployeePreference, EmployeePreferenceRepository>
        implements IEmployeePreferenceService {
    private final EmployeePreferenceRepository preferences;
    private final EmployeeRepository employees;
    public EmployeePreferenceService(EmployeePreferenceRepository preferences, EmployeeRepository employees) {
        this.preferences = preferences; this.employees = employees;
    }
    @Override public EmployeePreference create(String tenant, EmployeePreference value) {
        validate(tenant, value, null); return super.create(tenant, value);
    }
    @Override public EmployeePreference update(String tenant, EmployeePreference value) {
        if (value == null || value.getId() == null) throw new BadRequestException("Preference id is required.");
        preferences.findByTenantIgnoreCaseAndId(tenant, value.getId()).orElseThrow(() -> new ObjectNotFoundException("Preference not found."));
        validate(tenant, value, value.getId()); return super.update(tenant, value);
    }
    private void validate(String tenant, EmployeePreference value, Long updatingId) {
        if (value == null || value.getEmployee() == null || value.getEmployee().getId() == null
                || value.getDayOfWeek() == null || value.getDayOfWeek() < 1 || value.getDayOfWeek() > 7
                || value.getWeight() == null)
            throw new BadRequestException("Employee, weekday (1-7), and preference weight are required.");
        if (value.getActive() == null) value.setActive(true);
        value.setEmployee(employees.findForPreferenceUpdate(tenant, value.getEmployee().getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant.")));
        PreferenceWeightPolicy.validate(value.getWeight(), Boolean.TRUE.equals(value.getActive()),
                value.getEmployee().getId(), updatingId, preferences.findByTenantIgnoreCase(tenant));
    }
}
