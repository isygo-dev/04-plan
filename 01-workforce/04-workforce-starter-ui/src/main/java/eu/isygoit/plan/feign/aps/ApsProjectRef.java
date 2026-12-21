package eu.isygoit.plan.feign.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The part of an APS production project that the Workforce screens need, for example to show the home project of a
 * team (anti-corruption layer: the Workforce UI does not depend on the APS shared module). Unknown properties are
 * ignored.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProjectRef {
    private Long id;
    private String code;
    private String name;
    private String color;
    private Boolean active;
}
