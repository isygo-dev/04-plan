package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * An open APS customer order: a quantity of the product of a line, due by a date (copy of the APS contract; unknown
 * properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionOrder {
    private Long id;
    private String code;
    private String reference;
    private ApsProject project;
    private ApsProductionLine line;
    private Long siteId;
    private Long quantity;
    private LocalDate dueDate;
    private ApsProductionPriority priority;
    private Boolean splitAllowed;
    private Long minLotSize;
    private ApsProductionOrderStatus status;
    private Boolean active;
}
