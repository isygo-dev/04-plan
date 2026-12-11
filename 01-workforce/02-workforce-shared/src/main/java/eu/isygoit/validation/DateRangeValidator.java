package eu.isygoit.validation;

import eu.isygoit.dto.data.TeamMembershipDto;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, TeamMembershipDto> {

    @Override
    public boolean isValid(TeamMembershipDto value, ConstraintValidatorContext context) {
        return value == null || value.getStartDate() == null || value.getEndDate() == null
                || !value.getEndDate().isBefore(value.getStartDate());
    }
}
