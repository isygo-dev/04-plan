package eu.isygoit.ui.plan.workforce.views.academic.employee.dialog;

import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.files.OneFilesManager;
import eu.isygoit.ui.plan.workforce.views.academic.employee.EmployeeView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;

/**
 * Update dialog for {@link EmployeeDto}. The form itself lives in
 * {@link AbstractEmployeeFormDialog}; this class loads and updates the employee.
 *
 * <p>The existing profile photo is <b>downloaded</b> through
 * {@link EmployeeFacadeServiceApi} (see
 * {@link AbstractEmployeeFormDialog#downloadProfileImage(Long)}); the DTO's
 * static {@code imagePath} is only used as a fallback.
 */
@Slf4j
public class UpdateEmployeeDialog extends AbstractEmployeeFormDialog {

    private final EmployeeDto original;

    public UpdateEmployeeDialog(EmployeeView parentView,
                               EmployeeFacadeServiceApi service,
                               SiteFeignService siteService,
                               SkillFeignService skillService,
                               QualificationFeignService qualificationService,
                               TeamFeignService teamService,
                               MachineFeignService machineService,
                               EmployeeDto original,
                               Runnable onSuccess) {
        super(I18n.t("employee.dialog.update.title", original.getFirstName() + " " + original.getLastName()),
                onSuccess, "employee.dialog.update", parentView, service,
                siteService, skillService, qualificationService, teamService, machineService);
        this.original = original;
        setOkButtonText(I18n.t("employee.dialog.update.button"));

        buildForm();
        fillFrom(original);
        if (original.getOriginalFileName() != null && !original.getOriginalFileName().isBlank()) {
            singleFileManager.setFile(original);
        }
    }

    @Override
    String photoButtonKey() {
        return "employee.field.change.image";
    }

    @Override
    String singleFileDropKey() {
        return "employee.upload.drop.single.replace";
    }

    /**
     * Downloads the employee avatar for {@code fillFrom(...)}.
     */
    @Override
    protected byte[] downloadProfileImage(Long id) {
        if (service == null || id == null) return null;
        try {
            ResponseEntity<Resource> response = service.downloadImage(id);
            if (response != null
                    && response.getStatusCode().is2xxSuccessful()
                    && response.getBody() != null) {
                return response.getBody().getContentAsByteArray();
            }
        } catch (Exception e) {
            log.warn("Failed to download avatar for employee {}", id, e);
        }
        return null;
    }

    @Override
    OneFilesManager customizeSingleFile(OneFilesManager manager) {
        return manager
                .categoryUpdater((fileId, category) -> {
                    var response = service.updateFileCategory(original.getId(), category);
                    return response != null && response.getStatusCode().is2xxSuccessful()
                            && Boolean.TRUE.equals(response.getBody());
                })
                .downloader((fileId, version) -> service.downloadFile(original.getId(), null));
    }


    @Override
    EmployeeDto target() {
        return original;
    }

    @Override
    Long persist(EmployeeDto dto) {
        ResponseEntity<EmployeeDto> response;
        try {
            response = service.update(dto.getId(), dto);
        } catch (Exception e) {
            log.error("Failed to update employee {}", dto.getId(), e);
            append(I18n.t("employee.dialog.update.error", "—"));
            return null;
        }

        if (response == null || !response.getStatusCode().is2xxSuccessful()) {
            String reason = response == null
                    ? "no response"
                    : "HTTP " + response.getStatusCode();
            append(I18n.t("employee.dialog.update.error", reason));
            return null;
        }
        return dto.getId();
    }


}