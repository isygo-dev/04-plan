package eu.isygoit.dto.data;

import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalTime;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class ShiftTemplateDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    @NotNull @Valid private SiteDto site;
    @NotBlank private String name;
    @NotNull private ShiftCategory category;
    @NotNull private LocalTime startTime;
    @NotNull private LocalTime endTime;
    @NotNull @Min(0) @lombok.Builder.Default private Integer pauseMinutes = 0;
    private Integer netDurationMinutes;
    @Valid @lombok.Builder.Default private java.util.List<ShiftBreakDto> breaks = new java.util.ArrayList<>();
    @NotNull @lombok.Builder.Default private Boolean active = true;
}
