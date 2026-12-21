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
public class ApsProductionOrderCreateRequest {
    private String reference;
    private ApsEntityReference project;
    private ApsEntityReference line;
    private Long quantity;
    private LocalDate dueDate;
    private ApsProductionPriority priority;
    private Boolean splitAllowed;
    private Long minLotSize;
    private ApsProductionOrderStatus status;
    private Boolean active;
}
