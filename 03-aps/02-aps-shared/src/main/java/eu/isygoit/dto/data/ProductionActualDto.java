package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionActualDto extends AuditableIdAssignableDto<Long> {

    private Long id;

    @NotNull
    private Long lineId;

    private String lineCode;
    private String lineName;
    private String shiftName;

    @NotNull
    private LocalDate workDate;

    @NotNull
    private Long shiftTemplateId;

    @NotNull
    @Min(0)
    private Long producedQuantity;

    @Min(0)
    private Long scrapQuantity;

    @Size(max = 1000)
    private String comment;
}
