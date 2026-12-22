package eu.isygoit.ui.plan.workforce.views.academic.employee.dialog;

import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.plan.workforce.views.academic.employee.EmployeeView;
import org.springframework.http.ResponseEntity;


/**
 * Create dialog for {@link EmployeeDto}. The form itself lives in
 * {@link AbstractEmployeeFormDialog}; this class only creates the employee.
 */
public class CreateEmployeeDialog extends AbstractEmployeeFormDialog {

    public CreateEmployeeDialog(EmployeeView parentView,
                               EmployeeFacadeServiceApi service,
                               SiteFeignService siteService,
                               SkillFeignService skillService,
                               QualificationFeignService qualificationService,
                               TeamFeignService teamService,
                               MachineFeignService machineService,
                               Runnable onSuccess) {
        super(I18n.t("employee.dialog.create.title"), onSuccess, "employee.dialog.create",
                parentView, service, siteService, skillService, qualificationService, teamService, machineService);
        setOkButtonText(I18n.t("employee.dialog.create.button"));

        buildForm();
        statusCombo.setValue(IEnumEmployeeStatus.Types.ACTIVE);
    }

    @Override
    String photoButtonKey() {
        return "employee.field.upload.image";
    }

    @Override
    String singleFileDropKey() {
        return "employee.upload.drop.single";
    }

    @Override
    EmployeeDto target() {
        return new EmployeeDto();
    }

    @Override
    Long persist(EmployeeDto dto) {
        ResponseEntity<EmployeeDto> response;
        try {
            response = service.create(dto);
        } catch (Exception e) {
            append(I18n.t("employee.dialog.create.error", "—"));
            return null;
        }

        if (response == null
                || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null
                || response.getBody().getId() == null) {
            String reason = response == null
                    ? "no response"
                    : "HTTP " + response.getStatusCode();
            append(I18n.t("employee.dialog.create.error", reason));
            return null;
        }
        return response.getBody().getId();
    }
}