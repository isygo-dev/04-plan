package eu.isygoit.plan.feign.workforce;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The part of a Workforce machine that the APS screens need (anti-corruption layer: the APS UI does not depend on
 * the Workforce shared module). Unknown properties are ignored.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkforceMachineRef {
    private Long id;
    private String code;
    private String name;
    private Boolean active;
    private WorkforceSiteRef site;
}
