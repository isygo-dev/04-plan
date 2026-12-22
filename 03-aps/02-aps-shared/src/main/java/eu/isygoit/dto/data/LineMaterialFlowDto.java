package eu.isygoit.dto.data;

import eu.isygoit.enums.LineMaterialDirection;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineMaterialFlowDto {

    @NotNull
    private Long materialId;

    private String materialCode;
    private String materialName;

    @NotNull
    private LineMaterialDirection direction;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal quantityPerRun;
}
