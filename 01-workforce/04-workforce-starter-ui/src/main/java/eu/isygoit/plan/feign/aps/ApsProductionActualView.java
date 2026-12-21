package eu.isygoit.plan.feign.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionActualView {
    private Long id;
    private Long lineId;
    private String lineName;
    private LocalDate workDate;
    private Long shiftTemplateId;
    private String shiftName;
    private Long producedQuantity;
    private Long scrapQuantity;
}
