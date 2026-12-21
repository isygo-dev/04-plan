package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionEventDto extends AuditableIdAssignableDto<Long> {

    private Long id;

    @NotNull
    private Long scheduleId;

    @NotNull
    private ProductionEventType type;

    private ProductionEventStatus status;

    @NotNull
    private LocalDateTime occurredAt;

    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private LocalDateTime dueAt;
    private Long employeeId;
    private Long machineId;
    private Long teamId;
    private Long lineId;
    private Long orderId;

    @Min(1)
    private Long quantity;

    private LocalDateTime appliedAt;

    @Size(max = 1000)
    private String comment;
}
