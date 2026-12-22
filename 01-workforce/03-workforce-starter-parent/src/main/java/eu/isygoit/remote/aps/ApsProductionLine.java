package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * An APS production line with its machine needs, compatible machines, allowed shifts and dependencies (copy of the
 * APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionLine {
    private Long id;
    private String code;
    private ApsProject project;
    private Long siteId;
    private String name;
    private String outputLabel;
    private String unit;
    private Integer ratePerShift;
    private Long targetQuantity;
    private ApsTargetPeriod targetPeriod;
    private Integer yieldPercent;
    private String setupClass;
    private Long supervisorSkillId;
    private String supervisorSkillName;
    private Integer supervisorMinLevel;
    private List<ApsLineShift> allowedShifts = new ArrayList<>();
    private List<ApsLineMachineNeed> machineNeeds = new ArrayList<>();
    private List<ApsLineNeedMachine> needMachines = new ArrayList<>();
    private List<ApsLineDependency> dependencies = new ArrayList<>();
    private List<ApsLineMaterialFlow> materialFlows = new ArrayList<>();
    private Boolean active;
}
