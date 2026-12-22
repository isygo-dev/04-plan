package eu.isygoit.plan.feign.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsMaterialRef {
    private Long id;
    private String code;
    private String name;
    private String unit;
    private Long siteId;
    private Boolean active;
}
