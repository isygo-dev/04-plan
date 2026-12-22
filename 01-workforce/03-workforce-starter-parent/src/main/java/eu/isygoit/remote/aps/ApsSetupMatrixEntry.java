package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsSetupMatrixEntry {
    private Long id;
    private Long siteId;
    private String fromClass;
    private String toClass;
    private Integer setupMinutes;
}
