package eu.isygoit.remote.workforce;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The part of a Workforce site that APS needs (anti-corruption layer: APS does not depend on the Workforce shared
 * module, whose classes would collide with APS's own on the classpath). Unknown properties are ignored.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkforceSiteRef {
    private Long id;
    private String code;
    private String name;
    private Boolean active;
}
