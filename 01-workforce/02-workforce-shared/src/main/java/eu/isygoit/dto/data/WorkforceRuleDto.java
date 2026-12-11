package eu.isygoit.dto.data;

import eu.isygoit.enums.WorkforceRuleType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkforceRuleDto {

    @NotNull
    private WorkforceRuleType type;

    @NotNull
    @PositiveOrZero
    private Integer value;
}
