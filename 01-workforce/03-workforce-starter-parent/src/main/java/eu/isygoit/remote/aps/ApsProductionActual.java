package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionActual {
    private Long id;
    private Long lineId;
    private LocalDate workDate;
    private Long shiftTemplateId;
    private String shiftName;
    private Long producedQuantity;
    private Long scrapQuantity;
}
