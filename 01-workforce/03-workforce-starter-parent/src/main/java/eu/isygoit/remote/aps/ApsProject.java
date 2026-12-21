package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * An APS production project (copy of the APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProject {
    private Long id;
    private String code;
    private String name;
    private String description;
    private ApsProductionPriority priority;
    private LocalDate dueDate;
    private String color;
    private Long siteId;
    private String siteCode;
    private String siteName;
    private Boolean active;
}
