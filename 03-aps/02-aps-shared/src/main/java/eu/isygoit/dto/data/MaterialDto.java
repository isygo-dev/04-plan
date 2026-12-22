package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.MaterialKind;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MaterialDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotNull
    private Long siteId;

    private String siteCode;
    private String siteName;

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    private MaterialKind kind;

    @NotBlank
    @Size(max = 30)
    private String unit;

    @DecimalMin("0")
    private BigDecimal unitPrice;

    @NotNull
    @DecimalMin("0")
    private BigDecimal initialStock;

    @DecimalMin("0")
    private BigDecimal minStock;

    @DecimalMin("0")
    private BigDecimal maxStock;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer lossPercent;

    @NotNull
    private Boolean active;
}
