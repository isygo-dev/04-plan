package eu.isygoit.plan.feign.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionModelView {
    private List<ApsProjectRef> projects = new ArrayList<>();
    private List<ApsProductionLineOption> lines = new ArrayList<>();
    private List<ApsMaterialRef> materials = new ArrayList<>();
    private List<ApsProductionActualView> actuals = new ArrayList<>();
}
