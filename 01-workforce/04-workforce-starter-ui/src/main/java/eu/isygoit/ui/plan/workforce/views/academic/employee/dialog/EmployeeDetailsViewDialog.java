package eu.isygoit.ui.plan.workforce.views.academic.employee.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.server.StreamResource;
import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeQualificationAssignmentDto;
import eu.isygoit.dto.data.EmployeeSkillAssignmentDto;
import eu.isygoit.dto.data.EmployeeTeamMembershipDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.BidiLtr;
import eu.isygoit.ui.common.component.LocaleAwareDateFormat;
import eu.isygoit.ui.common.component.PhoneField;
import eu.isygoit.ui.common.dialog.DetailHero;
import eu.isygoit.ui.common.files.AdditionalFilesManager;
import eu.isygoit.ui.common.files.OneFilesManager;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceDetailsDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@CssImport(value = "./styles/upload-file-list-theme.scss", themeFor = "vaadin-upload")
public class EmployeeDetailsViewDialog extends WorkforceDetailsDialog {

    private final EmployeeDto dto;
    private final EmployeeFacadeServiceApi service;

    public EmployeeDetailsViewDialog(EmployeeDto dto, EmployeeFacadeServiceApi service) {
        super(I18n.t("employee.dialog.details.title",
                dto.getFirstName() + " " + dto.getLastName()));
        this.service = service;
        this.dto = reloadFullIfNeeded(dto, service);
        applyWidth(WorkforceDialogLayout.WIDTH_L);
        buildContent();
    }

    private static EmployeeDto reloadFullIfNeeded(EmployeeDto dto, EmployeeFacadeServiceApi service) {
        if (dto == null || dto.getId() == null || service == null) {
            return dto;
        }
        try {
            ResponseEntity<EmployeeDto> response = service.findById(dto.getId());
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            }
        } catch (Exception ex) {
            log.warn("Failed to reload full employee {}", dto.getId(), ex);
        }
        return dto;
    }

    private void buildContent() {
        addIdentityTab();
        addContactTab();
        addEmploymentTab();
        addSkillsTab();
        addQualificationsTab();
        addTeamsTab();
        addProfileHistoryTab();

        List<Component> files = new ArrayList<>();
        Component singleFile = buildSingleFileSection();
        if (singleFile != null) {
            files.add(singleFile);
        }
        files.add(buildMultiFileSection());
        addFilesTab(files.toArray(Component[]::new));
        addAuditTab(dto.getCreatedBy(), dto.getCreateDate(), dto.getUpdatedBy(), dto.getUpdateDate());
    }

    private void addIdentityTab() {
        Div grid = createDetailGrid();
        addFieldToGrid(grid, VaadinIcon.CODE, I18n.t("employee.field.code"), dash(dto.getCode()));
        addFieldToGrid(grid, VaadinIcon.USER, I18n.t("employee.field.title"), dash(dto.getTitle()));
        addFieldToGrid(grid, VaadinIcon.USER, I18n.t("employee.field.first.name"), dash(dto.getFirstName()));
        addFieldToGrid(grid, VaadinIcon.USER, I18n.t("employee.field.last.name"), dash(dto.getLastName()));

        VerticalLayout identity = WorkforceDialogLayout.stack();
        identity.add(buildHero(),
                createSection(I18n.t("employee.dialog.details.section.identity"), grid));
        addTab(I18n.t("employee.dialog.details.section.identity"), identity);
    }

    private void addContactTab() {
        Div grid = createDetailGrid();
        addFieldToGrid(grid, VaadinIcon.ENVELOPE, I18n.t("employee.field.email"), dash(dto.getEmail()));
        addFieldToGrid(grid, VaadinIcon.PHONE, I18n.t("employee.field.phone"),
                dash(PhoneField.forDisplay(dto.getPhone())));
        addTab(I18n.t("employee.dialog.details.section.contact"),
                createSection(I18n.t("employee.dialog.details.section.contact"), grid));
    }

    private void addEmploymentTab() {
        Div grid = createDetailGrid();
        WorkforceEnumTag.addDetailField(grid, VaadinIcon.INFO_CIRCLE, I18n.t("employee.field.status"),
                dto.getStatus(), "employee.status");
        addFieldToGrid(grid, VaadinIcon.CALENDAR, I18n.t("employee.field.entry.date"), date(dto.getEntryDate()));
        addFieldToGrid(grid, VaadinIcon.CALENDAR, I18n.t("employee.field.exit.date"), date(dto.getExitDate()));
        addFieldToGrid(grid, VaadinIcon.MAP_MARKER, I18n.t("employee.field.site"),
                dash(dto.getSite() == null ? null : dto.getSite().getName()));
        addTab(I18n.t("employee.dialog.details.section.employment"),
                createSection(I18n.t("employee.dialog.details.section.employment"), grid));
    }

    private void addSkillsTab() {
        Div grid = createDetailGrid();
        if (dto.getSkills() != null) {
            for (EmployeeSkillAssignmentDto assignment : dto.getSkills()) {
                String name = assignment.getSkill() == null ? "-" : assignment.getSkill().getName();
                String value = I18n.t("employee.skill.level") + " " + assignment.getLevel()
                        + " · " + date(assignment.getValidFrom()) + " – "
                        + (assignment.getValidTo() == null ? "-" : date(assignment.getValidTo()));
                addFieldToGrid(grid, VaadinIcon.STAR, name, value);
            }
        }
        addTab(I18n.t("employee.tab.skills"), createSection(I18n.t("employee.tab.skills"), grid));
    }

    private void addQualificationsTab() {
        Div grid = createDetailGrid();
        if (dto.getQualifications() != null) {
            for (EmployeeQualificationAssignmentDto assignment : dto.getQualifications()) {
                String name = assignment.getQualification() == null ? "-" : assignment.getQualification().getName();
                String value = I18n.t("employee.qualification.obtained") + " " + date(assignment.getObtainedOn())
                        + " · " + I18n.t("employee.qualification.expires") + " "
                        + (assignment.getExpiresOn() == null ? "-" : date(assignment.getExpiresOn()));
                if (assignment.getExpiresOn() != null) {
                    if (assignment.getExpiresOn().isBefore(LocalDate.now())) {
                        value += " · " + I18n.t("employee.qualification.expired");
                    } else if (!assignment.getExpiresOn().isAfter(LocalDate.now().plusDays(30))) {
                        value += " · " + I18n.t("employee.qualification.expiring");
                    }
                }
                addFieldToGrid(grid, VaadinIcon.CHECK_SQUARE_O, name, value);
            }
        }
        addTab(I18n.t("employee.tab.qualifications"),
                createSection(I18n.t("employee.tab.qualifications"), grid));
    }

    private void addTeamsTab() {
        Div grid = createDetailGrid();
        if (dto.getTeamMemberships() != null) {
            for (EmployeeTeamMembershipDto membership : dto.getTeamMemberships()) {
                String value = date(membership.getStartDate()) + " – "
                        + (membership.getEndDate() == null ? "-" : date(membership.getEndDate()));
                String name = membership.getTeamName() == null ? membership.getTeamCode() : membership.getTeamName();
                addFieldToGrid(grid, VaadinIcon.USERS, name, value);
            }
        }
        addTab(I18n.t("employee.tab.teams"), createSection(I18n.t("employee.tab.teams"), grid));
    }

    private void addProfileHistoryTab() {
        Div grid = createDetailGrid();
        if (dto.getProfileHistory() != null) {
            dto.getProfileHistory().stream()
                    .sorted(java.util.Comparator.comparing(
                            eu.isygoit.dto.data.EmployeeProfileChangeDto::getChangedAt,
                            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                    .forEach(change -> addFieldToGrid(grid, VaadinIcon.CLOCK,
                            change.getChangedBy(), change.getChangedAt() + " · " + translateHistoryFields(change.getChangedFields())));
        }
        addTab(I18n.t("employee.tab.history"), createSection(I18n.t("employee.tab.history"), grid));
    }

    private String translateHistoryFields(String fields) {
        if (fields == null || fields.isBlank()) {
            return "-";
        }
        return java.util.Arrays.stream(fields.split(","))
                .map(String::trim)
                .map(field -> I18n.t("employee.history.field." + field))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private Component buildHero() {
        String fullName = ((dto.getFirstName() == null ? "" : dto.getFirstName()) + " "
                + (dto.getLastName() == null ? "" : dto.getLastName())).trim();
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            fullName = dto.getTitle().trim() + " " + fullName;
        }
        Span code = new Span(dash(dto.getCode()));
        code.addClassName("status-chip");
        code.addClassName("status-chip--neutral");
        Component status = dto.getStatus() == null ? new Span()
                : WorkforceEnumTag.of(dto.getStatus(), "employee.status");

        return new DetailHero(downloadAvatar(), dto.getImagePath(), fullName,
                dto.getEmail(), code, status);
    }

    private StreamResource downloadAvatar() {
        if (service == null || dto.getId() == null) {
            return null;
        }
        try {
            ResponseEntity<Resource> response = service.downloadImage(dto.getId());
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                byte[] bytes = response.getBody().getContentAsByteArray();
                if (bytes.length > 0) {
                    return new StreamResource("employee_" + dto.getId() + ".jpg",
                            () -> new ByteArrayInputStream(bytes));
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to download avatar for employee {}", dto.getId(), ex);
        }
        return null;
    }

    private Component buildSingleFileSection() {
        if (dto.getOriginalFileName() == null || dto.getOriginalFileName().isBlank()) {
            return null;
        }
        OneFilesManager manager = OneFilesManager.create()
                .readOnly(true)
                .downloader((fileId, version) -> service.downloadFile(dto.getId(), null))
                .build();
        manager.setFile(dto);
        return manager;
    }

    private Component buildMultiFileSection() {
        return AdditionalFilesManager.from(dto.getAdditionalFiles())
                .emptyMessage(I18n.t("employee.dialog.details.files.empty"))
                .readOnly(true)
                .downloader((fileId, version) -> service.download(dto.getId(), fileId, version))
                .build();
    }

    private static String date(LocalDate value) {
        return value == null ? "-" : BidiLtr.wrap(LocaleAwareDateFormat.format(value));
    }
}
