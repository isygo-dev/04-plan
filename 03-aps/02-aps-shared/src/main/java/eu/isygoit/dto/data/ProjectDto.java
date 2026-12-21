package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.ProductionPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/**
 * A production project: groups production lines and carries their priority. The site belongs to the Workforce service;
 * {@code siteCode} and {@code siteName} are labels captured when the project is saved.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull
    private ProductionPriority priority;

    private LocalDate dueDate;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "The color must use the format #RRGGBB.")
    private String color;

    @NotNull
    private Long siteId;
    private String siteCode;
    private String siteName;

    @NotNull
    private Boolean active;
}
