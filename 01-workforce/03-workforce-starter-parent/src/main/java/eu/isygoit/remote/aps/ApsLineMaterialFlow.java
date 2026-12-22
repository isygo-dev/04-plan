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
public class ApsLineMaterialFlow {
    private Long materialId;
    private String materialCode;
    private String materialName;
    private ApsLineMaterialDirection direction;
    private BigDecimal quantityPerRun;
}
