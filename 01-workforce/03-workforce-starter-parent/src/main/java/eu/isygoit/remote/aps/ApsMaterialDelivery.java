package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsMaterialDelivery {
    private Long id;
    private Long materialId;
    private LocalDate deliveryDate;
    private Long shiftTemplateId;
    private BigDecimal quantity;
    private ApsMaterialDeliveryStatus status;
    private Integer delayHours;
}
