package eu.isygoit.dto.data;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor
public class CoverageSkillNeedDto {
    @NotNull @Valid private SkillDto skill;
    @NotNull @Min(1) @Max(5) private Integer minimumLevel;
}
