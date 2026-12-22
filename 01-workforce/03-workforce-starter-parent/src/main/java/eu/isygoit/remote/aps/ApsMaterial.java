package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsMaterial {
    private Long id;
    private String code;
    private Long siteId;
    private String name;
    private ApsMaterialKind kind;
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal initialStock;
    private BigDecimal minStock;
    private BigDecimal maxStock;
    private Integer lossPercent;
    private Boolean active;
}
