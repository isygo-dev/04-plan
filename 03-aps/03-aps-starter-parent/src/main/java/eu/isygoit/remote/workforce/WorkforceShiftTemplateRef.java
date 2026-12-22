package eu.isygoit.remote.workforce;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The part of a Workforce shift template that APS needs (anti-corruption layer, unknown properties ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkforceShiftTemplateRef {
    private Long id;
    private String code;
    private String name;
    private Boolean active;
    private WorkforceSiteRef site;
}
