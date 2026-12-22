package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleMaterialReservationDto extends AuditableIdAssignableDto<Long> {

    private Long id;

    @NotNull
    private Long projectId;

    @NotNull
    private Long materialId;

    @NotNull
    private LocalDate reservationDate;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal quantity;

    private String projectName;
    private String materialName;
    private String unit;
}
