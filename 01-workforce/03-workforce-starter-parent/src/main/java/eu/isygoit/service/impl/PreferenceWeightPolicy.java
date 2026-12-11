package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.EmployeePreference;
import java.util.List;
import java.util.Objects;

final class PreferenceWeightPolicy {
    static final int EMPLOYEE_TOTAL_CAP = 100;
    private PreferenceWeightPolicy() {}

    static void validate(int requested, boolean active, Long employeeId, Long updatingId, List<EmployeePreference> existing) {
        if (requested < 1 || requested > EMPLOYEE_TOTAL_CAP) {
            throw new BadRequestException("Preference weight must be between 1 and 100.");
        }
        int used = existing.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .filter(p -> p.getEmployee() != null && Objects.equals(employeeId, p.getEmployee().getId()))
                .filter(p -> !Objects.equals(updatingId, p.getId()))
                .mapToInt(p -> p.getWeight() == null ? 0 : p.getWeight())
                .sum();
        if (used + (active ? requested : 0) > EMPLOYEE_TOTAL_CAP) {
            throw new BadRequestException("The total active preference weight for an employee cannot exceed 100.");
        }
    }
}
