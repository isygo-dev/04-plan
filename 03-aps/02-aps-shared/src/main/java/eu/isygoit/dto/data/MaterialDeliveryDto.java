package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.MaterialDeliveryStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class MaterialDeliveryDto extends AuditableIdAssignableDto<Long> {

    private Long id;

    @NotBlank
    @Size(max = 100)
    private String reference;

    @NotNull
    private Long materialId;

    private String materialCode;
    private String materialName;
    private Long siteId;

    @NotNull
    private LocalDate deliveryDate;

    private Long shiftTemplateId;
    private String shiftName;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal quantity;

    @NotNull
    private MaterialDeliveryStatus status;

    @NotNull
    @Min(0)
    private Integer delayHours;
}
