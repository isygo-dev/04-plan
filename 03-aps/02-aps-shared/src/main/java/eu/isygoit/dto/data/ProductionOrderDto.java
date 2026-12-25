package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/**
 * A customer order: a quantity of the product of a production line, to be delivered by a due date. The site is the
 * site of the project; the priority defaults to the priority of the project.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionOrderDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    @Size(max = 50)
    private String reference;

    // No cascade validation: only the ids of the project and the line are read, the service reloads both.
    @NotNull
    private ProjectDto project;

    @NotNull
    private ProductionLineDto line;

    private Long siteId;

    @NotNull
    @Min(1)
    private Long quantity;

    @NotNull
    private LocalDate dueDate;

    private ProductionPriority priority;

    @lombok.Builder.Default
    private Boolean splitAllowed = true;

    @Min(1)
    private Long minLotSize;

    @lombok.Builder.Default
    private ProductionOrderStatus status = ProductionOrderStatus.PLANNED;

    @NotNull
    @lombok.Builder.Default
    private Boolean active = true;
}
