package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MachineDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    private String name;

    private String category;

    @NotNull
    @Valid
    private SiteDto site;

    /**
     * Number of productions that can run on the machine at the same time (default 1).
     */
    @Min(1)
    private Integer capacity;

    @DecimalMin("0")
    private BigDecimal hourlyRate;

    @NotNull
    private Boolean active;
}
