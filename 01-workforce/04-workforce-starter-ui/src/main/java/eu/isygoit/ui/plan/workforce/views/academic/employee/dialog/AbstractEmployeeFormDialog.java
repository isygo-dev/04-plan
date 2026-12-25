package eu.isygoit.ui.plan.workforce.views.academic.employee.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.data.EmployeeQualificationAssignmentDto;
import eu.isygoit.dto.data.EmployeeSkillAssignmentDto;
import eu.isygoit.dto.data.EmployeeTeamMembershipDto;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.EmployeeLinkedFileDto;
import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.component.MaskedDatePicker;
import eu.isygoit.ui.common.component.PhoneField;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.dialog.ProfilePhotoSection;
import eu.isygoit.ui.common.files.AdditionalFilesManager;
import eu.isygoit.ui.common.files.OneFilesManager;
import eu.isygoit.ui.common.validation.CommonValidators;
import eu.isygoit.ui.plan.workforce.views.academic.employee.EmployeeView;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceUploads;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static eu.isygoit.ui.common.files.LinkedFilesSupport.PendingFile;

@Slf4j
@CssImport(value = "./styles/upload-file-list-theme.scss", themeFor = "vaadin-upload")
abstract class AbstractEmployeeFormDialog extends AbstractEditionDialog {

    final EmployeeView parentView;
    final EmployeeFacadeServiceApi service;
    final SiteFeignService siteService;
    final SkillFeignService skillService;
    final QualificationFeignService qualificationService;
    final TeamFeignService teamService;
    final MachineFeignService machineService;
    private final String messagePrefix;

    TextField titleField;
    TextField firstNameField;
    TextField lastNameField;
    EmailField emailField;
    PhoneField phoneField;
    ComboBox<IEnumEmployeeStatus.Types> statusCombo;
    DatePicker entryDatePicker;
    DatePicker exitDatePicker;
    ComboBox<SiteDto> siteCombo;
    ComboBox<SkillDto> skillCombo;
    ComboBox<Integer> skillLevelCombo;
    DatePicker skillValidFromPicker;
    DatePicker skillValidToPicker;
    Grid<EmployeeSkillAssignmentDto> skillGrid;
    ComboBox<QualificationDto> qualificationCombo;
    DatePicker qualificationObtainedPicker;
    DatePicker qualificationExpiresPicker;
    TextField qualificationJustificationField;
    Grid<EmployeeQualificationAssignmentDto> qualificationGrid;
    ComboBox<TeamDto> teamCombo;
    DatePicker teamStartPicker;
    DatePicker teamEndPicker;
    Grid<EmployeeTeamMembershipDto> teamGrid;
    private MultiSelectComboBox<MachineDto> forbiddenMachinesCombo;
    private Button teamMembershipSaveButton;
    private EmployeeTeamMembershipDto editingTeamMembership;
    private List<SiteDto> sites = new ArrayList<>();
    private List<SkillDto> skills = new ArrayList<>();
    private List<QualificationDto> qualifications = new ArrayList<>();
    private List<TeamDto> teams = new ArrayList<>();
    private List<MachineDto> machines = new ArrayList<>();
    private final List<EmployeeSkillAssignmentDto> skillAssignments = new ArrayList<>();
    private final List<EmployeeQualificationAssignmentDto> qualificationAssignments = new ArrayList<>();
    private final List<EmployeeTeamMembershipDto> teamMemberships = new ArrayList<>();
    ProfilePhotoSection photoSection;
    OneFilesManager singleFileManager;
    AdditionalFilesManager<EmployeeLinkedFileDto> additionalFilesManager;

    AbstractEmployeeFormDialog(String title, Runnable onSuccess, String messagePrefix,
                               EmployeeView parentView, EmployeeFacadeServiceApi service,
                               SiteFeignService siteService, SkillFeignService skillService,
                               QualificationFeignService qualificationService, TeamFeignService teamService,
                               MachineFeignService machineService) {
        super(title, onSuccess);
        this.messagePrefix = messagePrefix;
        this.parentView = parentView;
        this.service = service;
        this.siteService = siteService;
        this.skillService = skillService;
        this.qualificationService = qualificationService;
        this.teamService = teamService;
        this.machineService = machineService;
    }

    abstract String photoButtonKey();

    abstract String singleFileDropKey();

    abstract EmployeeDto target();

    abstract Long persist(EmployeeDto dto);

    OneFilesManager customizeSingleFile(OneFilesManager manager) {
        return manager;
    }

    protected byte[] downloadProfileImage(Long id) {
        return null;
    }

    final void buildForm() {
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        photoSection = new ProfilePhotoSection(
                I18n.t("employee.field.profile.image"),
                I18n.t("employee.field.profile.image.help"),
                I18n.t(photoButtonKey()),
                I18n.t("employee.field.image.remove"));

        VerticalLayout root = WorkforceDialogLayout.stack();
        root.add(photoSection, buildTabs());
        add(root);
    }

    private Component buildTabs() {
        TabSheet tabs = new TabSheet();
        tabs.setWidthFull();
        tabs.add(new Tab(I18n.t("employee.tab.identity")), buildIdentityTab());
        tabs.add(new Tab(I18n.t("employee.tab.contact")), buildContactTab());
        tabs.add(new Tab(I18n.t("employee.tab.employment")), buildEmploymentTab());
        tabs.add(new Tab(I18n.t("employee.tab.skills")), buildSkillsTab());
        tabs.add(new Tab(I18n.t("employee.tab.qualifications")), buildQualificationsTab());
        tabs.add(new Tab(I18n.t("employee.tab.teams")), buildTeamsTab());
        tabs.add(new Tab(I18n.t("employee.tab.forbiddenMachines")), buildForbiddenMachinesTab());
        tabs.add(new Tab(I18n.t("employee.tab.files")), buildFilesTab());
        return tabs;
    }

    private Component buildIdentityTab() {
        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.section.identity"), VaadinIcon.USER_CARD);
        FormLayout form = WorkforceDialogLayout.responsiveForm();

        titleField = new TextField(I18n.t("employee.field.title"));
        titleField.setTooltipText(I18n.t("employee.dialog.tooltip.title"));
        titleField.setPlaceholder(I18n.t("employee.field.title.placeholder"));
        firstNameField = requiredText("employee.field.first.name", "employee.field.first.name.placeholder");
        firstNameField.setTooltipText(I18n.t("employee.dialog.tooltip.firstName"));
        lastNameField = requiredText("employee.field.last.name", "employee.field.last.name.placeholder");
        lastNameField.setTooltipText(I18n.t("employee.dialog.tooltip.lastName"));

        form.add(titleField, 2);
        form.add(firstNameField, lastNameField);
        section.add(form);
        return section;
    }

    private Component buildContactTab() {
        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.section.contact"), VaadinIcon.PHONE);
        FormLayout form = WorkforceDialogLayout.responsiveForm();

        emailField = new EmailField(I18n.t("employee.field.email"));
        emailField.setTooltipText(I18n.t("employee.dialog.tooltip.email"));
        emailField.setPlaceholder(I18n.t("employee.field.email.placeholder"));
        emailField.setClearButtonVisible(true);

        phoneField = new PhoneField(I18n.t("employee.field.phone"));
        phoneField.setTooltipText(I18n.t("employee.dialog.tooltip.phone"));
        phoneField.setPlaceholder(I18n.t("employee.field.phone.placeholder"));

        form.add(emailField, phoneField);
        section.add(form);
        return section;
    }

    private Component buildEmploymentTab() {
        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.section.employment"), VaadinIcon.BRIEFCASE);
        FormLayout form = WorkforceDialogLayout.responsiveForm();

        statusCombo = new ComboBox<>(I18n.t("employee.field.status"));
        statusCombo.setTooltipText(I18n.t("employee.dialog.tooltip.status"));
        statusCombo.setItems(IEnumEmployeeStatus.Types.values());
        statusCombo.setItemLabelGenerator(status -> I18n.t("employee.status." + status.name()));
        statusCombo.setRequired(true);

        entryDatePicker = new DatePicker(I18n.t("employee.field.entry.date"));
        entryDatePicker.setTooltipText(I18n.t("employee.dialog.tooltip.entryDate"));
        MaskedDatePicker.applyMask(entryDatePicker);

        exitDatePicker = new DatePicker(I18n.t("employee.field.exit.date"));
        exitDatePicker.setTooltipText(I18n.t("employee.dialog.tooltip.exitDate"));
        MaskedDatePicker.applyMask(exitDatePicker);

        siteCombo = new ComboBox<>(I18n.t("employee.field.site"));
        siteCombo.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        siteCombo.setItems(loadSites());
        siteCombo.setItemLabelGenerator(site -> site.getName() + " (" + site.getCode() + ")");
        siteCombo.setClearButtonVisible(true);
        siteCombo.addValueChangeListener(event -> {
            if (event.isFromClient() && forbiddenMachinesCombo != null) {
                forbiddenMachinesCombo.clear();
            }
            updateForbiddenMachineOptions();
        });

        form.add(statusCombo, siteCombo);
        form.add(entryDatePicker, exitDatePicker);
        section.add(form);
        return section;
    }

    private Component buildForbiddenMachinesTab() {
        forbiddenMachinesCombo = new MultiSelectComboBox<>(I18n.t("employee.field.forbiddenMachines"));
        forbiddenMachinesCombo.setTooltipText(I18n.t("employee.field.forbiddenMachines.help"));
        forbiddenMachinesCombo.setItemLabelGenerator(machine -> machine.getName() + " (" + machine.getCode() + ")");
        forbiddenMachinesCombo.setWidthFull();
        machines = loadMachines();
        updateForbiddenMachineOptions();

        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.tab.forbiddenMachines"), VaadinIcon.BAN);
        section.add(WorkforceDialogLayout.help(I18n.t("employee.field.forbiddenMachines.help")),
                forbiddenMachinesCombo);
        return section;
    }

    private void updateForbiddenMachineOptions() {
        if (forbiddenMachinesCombo == null || siteCombo == null) {
            return;
        }
        Long siteId = siteCombo.getValue() == null ? null : siteCombo.getValue().getId();
        Set<Long> selectedIds = forbiddenMachinesCombo.getValue().stream()
                .map(MachineDto::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<MachineDto> options = machines.stream()
                .filter(machine -> machine.getSite() != null && Objects.equals(machine.getSite().getId(), siteId))
                .filter(machine -> Boolean.TRUE.equals(machine.getActive()) || selectedIds.contains(machine.getId()))
                .toList();
        forbiddenMachinesCombo.setItems(options);
        forbiddenMachinesCombo.setValue(options.stream().filter(machine -> selectedIds.contains(machine.getId()))
                .collect(Collectors.toSet()));
    }

    private Component buildSkillsTab() {
        skillCombo = new ComboBox<>(I18n.t("employee.skill.add.catalog"));
        skillCombo.setTooltipText(I18n.t("employee.dialog.tooltip.skill"));
        skills = loadSkills();
        skillCombo.setItems(skills);
        skillCombo.setItemLabelGenerator(skill -> skill.getName() + " (" + skill.getCode() + ")");

        skillLevelCombo = new ComboBox<>(I18n.t("employee.skill.level"));
        skillLevelCombo.setTooltipText(I18n.t("employee.dialog.tooltip.skillLevel"));
        skillLevelCombo.setItems(1, 2, 3, 4, 5);
        skillLevelCombo.setValue(3);
        skillValidFromPicker = new DatePicker(I18n.t("employee.assignment.valid.from"));
        skillValidFromPicker.setTooltipText(I18n.t("employee.dialog.tooltip.skillValidFrom"));
        skillValidFromPicker.setValue(LocalDate.now());
        MaskedDatePicker.applyMask(skillValidFromPicker);
        skillValidToPicker = new DatePicker(I18n.t("employee.assignment.valid.to"));
        skillValidToPicker.setTooltipText(I18n.t("employee.dialog.tooltip.skillValidTo"));
        MaskedDatePicker.applyMask(skillValidToPicker);
        Button add = new Button(I18n.t("employee.skill.add"), event -> addSkillAssignment());

        skillGrid = new Grid<>();
        skillGrid.setAllRowsVisible(true);
        skillGrid.addColumn(row -> row.getSkill() == null ? "" : row.getSkill().getName())
                .setHeader(I18n.t("employee.skill.add.catalog")).setAutoWidth(true);
        skillGrid.addColumn(EmployeeSkillAssignmentDto::getLevel)
                .setHeader(I18n.t("employee.skill.level")).setAutoWidth(true);
        skillGrid.addColumn(EmployeeSkillAssignmentDto::getValidFrom)
                .setHeader(I18n.t("employee.assignment.valid.from")).setAutoWidth(true);
        skillGrid.addColumn(EmployeeSkillAssignmentDto::getValidTo)
                .setHeader(I18n.t("employee.assignment.valid.to")).setAutoWidth(true);
        skillGrid.addComponentColumn(row -> new Button(VaadinIcon.TRASH.create(), event -> {
            skillAssignments.remove(row);
            skillGrid.setItems(skillAssignments);
        })).setHeader(I18n.t("employee.assignment.remove")).setAutoWidth(true);

        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.tab.skills"), VaadinIcon.STAR);
        section.add(new HorizontalLayout(skillCombo, skillLevelCombo, skillValidFromPicker, skillValidToPicker, add),
                skillGrid);
        return section;
    }

    private Component buildQualificationsTab() {
        qualificationCombo = new ComboBox<>(I18n.t("employee.qualification.add.catalog"));
        qualificationCombo.setTooltipText(I18n.t("employee.dialog.tooltip.qualification"));
        qualifications = loadQualifications();
        qualificationCombo.setItems(qualifications);
        qualificationCombo.setItemLabelGenerator(value -> value.getName() + " (" + value.getCode() + ")");
        qualificationObtainedPicker = new DatePicker(I18n.t("employee.qualification.obtained"));
        qualificationObtainedPicker.setTooltipText(I18n.t("employee.dialog.tooltip.qualificationObtained"));
        qualificationObtainedPicker.setValue(LocalDate.now());
        MaskedDatePicker.applyMask(qualificationObtainedPicker);
        qualificationExpiresPicker = new DatePicker(I18n.t("employee.qualification.expires"));
        qualificationExpiresPicker.setTooltipText(I18n.t("employee.dialog.tooltip.qualificationExpires"));
        MaskedDatePicker.applyMask(qualificationExpiresPicker);
        qualificationJustificationField = new TextField(I18n.t("employee.qualification.justification"));
        qualificationJustificationField.setTooltipText(I18n.t("employee.dialog.tooltip.qualificationJustification"));
        Button add = new Button(I18n.t("employee.qualification.add"), event -> addQualificationAssignment());

        qualificationGrid = new Grid<>();
        qualificationGrid.setAllRowsVisible(true);
        qualificationGrid.addColumn(row -> row.getQualification() == null ? "" : row.getQualification().getName())
                .setHeader(I18n.t("employee.qualification.add.catalog")).setAutoWidth(true);
        qualificationGrid.addColumn(EmployeeQualificationAssignmentDto::getObtainedOn)
                .setHeader(I18n.t("employee.qualification.obtained")).setAutoWidth(true);
        qualificationGrid.addColumn(EmployeeQualificationAssignmentDto::getExpiresOn)
                .setHeader(I18n.t("employee.qualification.expires")).setAutoWidth(true);
        qualificationGrid.addComponentColumn(row ->
                new com.vaadin.flow.component.html.Span(qualificationExpiryState(row.getExpiresOn())))
                .setHeader(I18n.t("employee.qualification.alert")).setAutoWidth(true);
        qualificationGrid.addComponentColumn(row -> new Button(VaadinIcon.TRASH.create(), event -> {
            qualificationAssignments.remove(row);
            qualificationGrid.setItems(qualificationAssignments);
        })).setHeader(I18n.t("employee.assignment.remove")).setAutoWidth(true);

        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.tab.qualifications"), VaadinIcon.CHECK_SQUARE_O);
        section.add(new HorizontalLayout(qualificationCombo, qualificationObtainedPicker,
                        qualificationExpiresPicker, qualificationJustificationField, add),
                qualificationGrid);
        return section;
    }

    private Component buildTeamsTab() {
        teamCombo = new ComboBox<>(I18n.t("employee.team.add"));
        teamCombo.setTooltipText(I18n.t("employee.dialog.tooltip.team"));
        teams = loadTeams();
        teamCombo.setItems(teams);
        teamCombo.setItemLabelGenerator(team -> team.getName() + " (" + team.getCode() + ")");
        teamStartPicker = new DatePicker(I18n.t("employee.team.start"));
        teamStartPicker.setTooltipText(I18n.t("employee.dialog.tooltip.teamStart"));
        teamStartPicker.setValue(LocalDate.now());
        MaskedDatePicker.applyMask(teamStartPicker);
        teamEndPicker = new DatePicker(I18n.t("employee.team.end"));
        teamEndPicker.setTooltipText(I18n.t("employee.dialog.tooltip.teamEnd"));
        MaskedDatePicker.applyMask(teamEndPicker);
        teamMembershipSaveButton = new Button(I18n.t("employee.team.add.button"),
                event -> addTeamMembership());

        teamGrid = new Grid<>();
        teamGrid.setAllRowsVisible(true);
        teamGrid.addColumn(EmployeeTeamMembershipDto::getTeamName)
                .setHeader(I18n.t("employee.team.add")).setAutoWidth(true);
        teamGrid.addColumn(EmployeeTeamMembershipDto::getStartDate)
                .setHeader(I18n.t("employee.team.start")).setAutoWidth(true);
        teamGrid.addColumn(EmployeeTeamMembershipDto::getEndDate)
                .setHeader(I18n.t("employee.team.end")).setAutoWidth(true);
        teamGrid.addComponentColumn(row -> {
            Button edit = new Button(VaadinIcon.EDIT.create(), event -> editTeamMembership(row));
            edit.setAriaLabel(I18n.t("employee.team.edit"));
            Button remove = new Button(VaadinIcon.TRASH.create(), event -> {
                if (editingTeamMembership == row) {
                    editingTeamMembership = null;
                    teamMembershipSaveButton.setText(I18n.t("employee.team.add.button"));
                }
                teamMemberships.remove(row);
                teamGrid.setItems(teamMemberships);
            });
            remove.setAriaLabel(I18n.t("employee.assignment.remove"));
            return new HorizontalLayout(edit, remove);
        }).setHeader(I18n.t("employee.assignment.remove")).setAutoWidth(true);

        VerticalLayout section = WorkforceDialogLayout.section(
                I18n.t("employee.tab.teams"), VaadinIcon.USERS);
        section.add(new HorizontalLayout(teamCombo, teamStartPicker, teamEndPicker, teamMembershipSaveButton), teamGrid);
        return section;
    }

    private void addSkillAssignment() {
        SkillDto skill = skillCombo.getValue();
        if (skill == null || skillValidFromPicker.getValue() == null) {
            append(I18n.t("employee.skill.validation"));
            return;
        }
        if (skillAssignments.stream().anyMatch(row -> row.getSkill() != null
                && skill.getId().equals(row.getSkill().getId())
                && skillValidFromPicker.getValue().equals(row.getValidFrom()))) {
            append(I18n.t("employee.skill.duplicate"));
            return;
        }
        skillAssignments.add(EmployeeSkillAssignmentDto.builder()
                .skill(skill).level(skillLevelCombo.getValue())
                .validFrom(skillValidFromPicker.getValue()).validTo(skillValidToPicker.getValue()).build());
        skillGrid.setItems(skillAssignments);
        skillCombo.clear();
    }

    private void addQualificationAssignment() {
        QualificationDto qualification = qualificationCombo.getValue();
        LocalDate obtainedOn = qualificationObtainedPicker.getValue();
        if (qualification == null || obtainedOn == null) {
            append(I18n.t("employee.qualification.validation"));
            return;
        }
        if (qualificationAssignments.stream().anyMatch(row -> row.getQualification() != null
                && qualification.getId().equals(row.getQualification().getId())
                && obtainedOn.equals(row.getObtainedOn()))) {
            append(I18n.t("employee.qualification.duplicate"));
            return;
        }
        LocalDate expiresOn = qualification.getValidityDays() == null
                ? qualificationExpiresPicker.getValue()
                : obtainedOn.plusDays(qualification.getValidityDays());
        if (Boolean.TRUE.equals(qualification.getRegulated()) && expiresOn == null) {
            append(I18n.t("employee.qualification.expiry.required"));
            return;
        }
        qualificationAssignments.add(EmployeeQualificationAssignmentDto.builder()
                .qualification(qualification).obtainedOn(obtainedOn).expiresOn(expiresOn)
                .justification(blankToNull(qualificationJustificationField.getValue())).build());
        qualificationGrid.setItems(qualificationAssignments);
        qualificationCombo.clear();
        qualificationJustificationField.clear();
    }

    private void addTeamMembership() {
        TeamDto team = teamCombo.getValue();
        LocalDate start = teamStartPicker.getValue();
        LocalDate end = teamEndPicker.getValue();
        if (team == null || start == null || (end != null && end.isBefore(start))) {
            append(I18n.t("employee.team.validation"));
            return;
        }
        if (teamMemberships.stream().anyMatch(row -> row != editingTeamMembership
                && team.getId().equals(row.getTeamId()) && start.equals(row.getStartDate()))) {
            append(I18n.t("employee.team.duplicate"));
            return;
        }
        EmployeeTeamMembershipDto updated = EmployeeTeamMembershipDto.builder()
                .teamId(team.getId()).teamCode(team.getCode()).teamName(team.getName())
                .startDate(start).endDate(end).build();
        if (editingTeamMembership == null) {
            teamMemberships.add(updated);
        } else {
            int index = teamMemberships.indexOf(editingTeamMembership);
            if (index >= 0) {
                teamMemberships.set(index, updated);
            }
            editingTeamMembership = null;
            teamMembershipSaveButton.setText(I18n.t("employee.team.add.button"));
        }
        teamGrid.setItems(teamMemberships);
        teamCombo.clear();
    }

    private void editTeamMembership(EmployeeTeamMembershipDto membership) {
        TeamDto selected = teams.stream()
                .filter(team -> team.getId().equals(membership.getTeamId()))
                .findFirst()
                .orElse(null);
        if (selected == null) {
            append(I18n.t("employee.reference.load.error"));
            return;
        }
        editingTeamMembership = membership;
        teamCombo.setValue(selected);
        teamStartPicker.setValue(membership.getStartDate());
        teamEndPicker.setValue(membership.getEndDate());
        teamMembershipSaveButton.setText(I18n.t("employee.team.update.button"));
    }

    private List<SiteDto> loadSites() {
        try {
            ResponseEntity<List<SiteDto>> response = siteService.findAllListFull();
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().stream().filter(site -> Boolean.TRUE.equals(site.getActive())).toList();
            }
        } catch (Exception exception) {
            log.error("Failed to load sites for employee form", exception);
        }
        append(I18n.t("employee.reference.load.error"));
        return List.of();
    }

    private List<SkillDto> loadSkills() {
        try {
            ResponseEntity<List<SkillDto>> response = skillService.findAllListFull();
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().stream().filter(skill -> Boolean.TRUE.equals(skill.getActive())).toList();
            }
        } catch (Exception exception) {
            log.error("Failed to load skills for employee form", exception);
        }
        append(I18n.t("employee.reference.load.error"));
        return List.of();
    }

    private List<QualificationDto> loadQualifications() {
        try {
            ResponseEntity<List<QualificationDto>> response = qualificationService.findAllListFull();
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().stream()
                        .filter(qualification -> Boolean.TRUE.equals(qualification.getActive())).toList();
            }
        } catch (Exception exception) {
            log.error("Failed to load qualifications for employee form", exception);
        }
        append(I18n.t("employee.reference.load.error"));
        return List.of();
    }

    private List<TeamDto> loadTeams() {
        try {
            ResponseEntity<List<TeamDto>> response = teamService.findAllListFull();
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().stream().filter(team -> Boolean.TRUE.equals(team.getActive())).toList();
            }
        } catch (Exception exception) {
            log.error("Failed to load teams for employee form", exception);
        }
        append(I18n.t("employee.reference.load.error"));
        return List.of();
    }

    private List<MachineDto> loadMachines() {
        try {
            ResponseEntity<List<MachineDto>> response = machineService.findAllListFull();
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            }
        } catch (Exception exception) {
            log.error("Failed to load machines for employee form", exception);
        }
        append(I18n.t("employee.reference.load.error"));
        return List.of();
    }

    private String qualificationExpiryState(LocalDate expiresOn) {
        if (expiresOn == null) return "";
        if (expiresOn.isBefore(LocalDate.now())) return I18n.t("employee.qualification.expired");
        if (!expiresOn.isAfter(LocalDate.now().plusDays(30))) {
            return I18n.t("employee.qualification.expiring");
        }
        return "";
    }

    private Component buildFilesTab() {
        VerticalLayout tab = WorkforceDialogLayout.stack();

        VerticalLayout primarySection = WorkforceDialogLayout.section(
                I18n.t("employee.field.primary.document"), VaadinIcon.FILE_TEXT_O);
        singleFileManager = customizeSingleFile(OneFilesManager.create()
                .dropLabel(I18n.t(singleFileDropKey()))
                .staging(true)
                .maxFileSize(WorkforceUploads.MAX_FILE_BYTES)
                .acceptedMimeTypes(WorkforceUploads.DOCUMENT_MIME_TYPES))
                .build();
        primarySection.add(
                WorkforceDialogLayout.help(I18n.t("employee.field.primary.document.help")),
                singleFileManager);

        VerticalLayout additionalSection = WorkforceDialogLayout.section(
                I18n.t("employee.field.additional.files"), VaadinIcon.FILE);
        additionalFilesManager = AdditionalFilesManager.<EmployeeLinkedFileDto>empty()
                .dropLabel(I18n.t("employee.upload.drop.multi"))
                .staging(true)
                .maxFileSize(WorkforceUploads.MAX_FILE_BYTES)
                .acceptedMimeTypes(WorkforceUploads.DOCUMENT_MIME_TYPES)
                .build();
        additionalSection.add(
                WorkforceDialogLayout.help(I18n.t("employee.field.additional.files.help")),
                additionalFilesManager);

        tab.add(primarySection, additionalSection);
        return tab;
    }

    final void fillFrom(EmployeeDto dto) {
        titleField.setValue(nvl(dto.getTitle()));
        firstNameField.setValue(nvl(dto.getFirstName()));
        lastNameField.setValue(nvl(dto.getLastName()));
        emailField.setValue(nvl(dto.getEmail()));
        phoneField.setValue(nvl(dto.getPhone()));
        statusCombo.setValue(dto.getStatus());
        entryDatePicker.setValue(dto.getEntryDate());
        exitDatePicker.setValue(dto.getExitDate());
        SiteDto employeeSite = dto.getSite();
        if (employeeSite != null && findSiteById(employeeSite.getId()) == null) {
            sites.add(employeeSite);
            siteCombo.setItems(sites);
        }
        siteCombo.setValue(findSiteById(employeeSite == null ? null : employeeSite.getId()));
        Set<Long> forbiddenIds = dto.getForbiddenMachineIds() == null ? Set.of()
                : dto.getForbiddenMachineIds().stream().filter(Objects::nonNull).collect(Collectors.toSet());
        forbiddenMachinesCombo.setItems(machines.stream()
                .filter(machine -> machine.getSite() != null && employeeSite != null
                        && Objects.equals(machine.getSite().getId(), employeeSite.getId()))
                .toList());
        forbiddenMachinesCombo.setValue(machines.stream()
                .filter(machine -> forbiddenIds.contains(machine.getId()))
                .filter(machine -> machine.getSite() != null && employeeSite != null
                        && Objects.equals(machine.getSite().getId(), employeeSite.getId()))
                .collect(Collectors.toSet()));
        updateForbiddenMachineOptions();
        skillAssignments.clear();
        if (dto.getSkills() != null) skillAssignments.addAll(dto.getSkills());
        skillGrid.setItems(skillAssignments);
        qualificationAssignments.clear();
        if (dto.getQualifications() != null) qualificationAssignments.addAll(dto.getQualifications());
        qualificationGrid.setItems(qualificationAssignments);
        teamMemberships.clear();
        if (dto.getTeamMemberships() != null) teamMemberships.addAll(dto.getTeamMemberships());
        for (EmployeeTeamMembershipDto membership : teamMemberships) {
            if (membership.getTeamId() != null && teams.stream()
                    .noneMatch(team -> membership.getTeamId().equals(team.getId()))) {
                teams.add(TeamDto.builder()
                        .id(membership.getTeamId())
                        .code(membership.getTeamCode())
                        .name(membership.getTeamName())
                        .active(false)
                        .build());
            }
        }
        teamCombo.setItems(teams);
        teamGrid.setItems(teamMemberships);

        if (dto.getOriginalFileName() != null && !dto.getOriginalFileName().isBlank()) {
            singleFileManager.setFile(dto);
        }
        additionalFilesManager.setFiles(dto.getAdditionalFiles() == null
                ? new ArrayList<>()
                : new ArrayList<>(dto.getAdditionalFiles()));
        applyExistingPhoto(dto);
    }

    private void applyTo(EmployeeDto dto) {
        dto.setTitle(blankToNull(titleField.getValue()));
        dto.setFirstName(firstNameField.getValue().trim());
        dto.setLastName(lastNameField.getValue().trim());
        dto.setEmail(blankToNull(emailField.getValue()));
        dto.setPhone(blankToNull(phoneField.getValue()));
        dto.setStatus(statusCombo.getValue());
        dto.setEntryDate(entryDatePicker.getValue());
        dto.setExitDate(exitDatePicker.getValue());
        dto.setSite(siteCombo.getValue());
        dto.setSkills(new ArrayList<>(skillAssignments));
        dto.setQualifications(new ArrayList<>(qualificationAssignments));
        dto.setTeamMemberships(new ArrayList<>(teamMemberships));
        dto.setForbiddenMachineIds(forbiddenMachinesCombo.getValue().stream()
                .map(MachineDto::getId).filter(Objects::nonNull).toList());
        dto.setFileCategory(singleFileManager.getFileCategory());
    }

    private boolean isValid() {
        if (firstNameField.getValue().isBlank()) {
            append(I18n.t("employee.error.first.name.required"));
            return false;
        }
        if (lastNameField.getValue().isBlank()) {
            append(I18n.t("employee.error.last.name.required"));
            return false;
        }
        if (!emailField.getValue().isBlank()
                && CommonValidators.email(I18n.t("employee.error.email.invalid"))
                .apply(emailField.getValue(), null).isError()) {
            append(I18n.t("employee.error.email.invalid"));
            return false;
        }
        if (!phoneField.getValue().isBlank()
                && CommonValidators.phone(I18n.t("employee.error.phone.invalid"))
                .apply(phoneField.getValue(), null).isError()) {
            append(I18n.t("employee.error.phone.invalid"));
            return false;
        }
        if (statusCombo.getValue() == null) {
            append(I18n.t("employee.error.status.required"));
            return false;
        }
        if (entryDatePicker.getValue() != null && exitDatePicker.getValue() != null
                && exitDatePicker.getValue().isBefore(entryDatePicker.getValue())) {
            append(I18n.t("employee.error.exit.date.before.entry"));
            return false;
        }
        if (skillAssignments.stream().anyMatch(row -> row.getLevel() == null
                || row.getLevel() < 1 || row.getLevel() > 5 || row.getValidFrom() == null
                || (row.getValidTo() != null && row.getValidTo().isBefore(row.getValidFrom())))) {
            append(I18n.t("employee.skill.validation"));
            return false;
        }
        if (qualificationAssignments.stream().anyMatch(row -> row.getQualification() == null
                || row.getObtainedOn() == null
                || (row.getExpiresOn() != null && row.getExpiresOn().isBefore(row.getObtainedOn()))
                || (Boolean.TRUE.equals(row.getQualification().getRegulated()) && row.getExpiresOn() == null))) {
            append(I18n.t("employee.qualification.validation"));
            return false;
        }
        if (teamMemberships.stream().anyMatch(row -> row.getStartDate() == null
                || (row.getEndDate() != null && row.getEndDate().isBefore(row.getStartDate())))) {
            append(I18n.t("employee.team.validation"));
            return false;
        }
        return true;
    }

    private SiteDto findSiteById(Long id) {
        if (id == null) return null;
        return sites.stream().filter(site -> id.equals(site.getId())).findFirst().orElse(null);
    }

    @Override
    protected final boolean onOk() {
        if (!isValid()) {
            return false;
        }
        parentView.showLoading(true);
        try {
            EmployeeDto dto = target();
            applyTo(dto);
            Long employeeId = persist(dto);
            if (employeeId == null) {
                return false;
            }

            int failures = uploadAttachments(employeeId);
            append(failures == 0
                    ? I18n.t(messagePrefix + ".success")
                    : I18n.t(messagePrefix + ".success.with.warnings", failures));
            return true;
        } catch (Exception e) {
            log.error("Error saving employee", e);
            append(I18n.t(messagePrefix + ".error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(e)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private int uploadAttachments(Long employeeId) {
        int failures = 0;

        if (photoSection.getSelectedFile() != null) {
            try {
                ResponseEntity<EmployeeDto> response =
                        service.uploadImage(employeeId, photoSection.getSelectedFile());
                if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                    failures++;
                    append(I18n.t("employee.image.upload.error",
                            eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                }
            } catch (Exception ex) {
                failures++;
                log.error("Image upload failed for employee {}", employeeId, ex);
                append(I18n.t("employee.image.upload.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            }
        }

        if (singleFileManager.isMarkedForDeletion() && singleFileManager.getPendingFile() == null) {
            try {
                service.deleteFile(employeeId);
            } catch (Exception ex) {
                failures++;
                log.error("Single file delete failed for employee {}", employeeId, ex);
                append(I18n.t("employee.file.delete.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            }
        }
        if (singleFileManager.getPendingFile() != null) {
            try {
                ResponseEntity<EmployeeDto> response =
                        service.uploadFile(employeeId, singleFileManager.getPendingFile().toMultipartFile());
                singleFileManager.getPendingFile().storeSingleCategory(
                        category -> service.updateFileCategory(employeeId, category));
                if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                    failures++;
                    append(I18n.t("employee.file.upload.error",
                            eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                }
            } catch (Exception ex) {
                failures++;
                log.error("Single file upload failed for employee {}", employeeId, ex);
                append(I18n.t("employee.file.upload.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            }
        }

        for (PendingFile pending : additionalFilesManager.getPendingFiles()) {
            try {
                ResponseEntity<List<EmployeeLinkedFileDto>> response =
                        service.uploadAdditionalFile(employeeId, pending.toMultipartFile());
                pending.storeCategory(response,
                        (fileId, category) -> service.updateAdditionalFileCategory(employeeId, fileId, category));
                if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                    failures++;
                    append(I18n.t("employee.upload.error",
                            eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                }
            } catch (Exception ex) {
                failures++;
                log.error("Additional file upload failed for employee {}", employeeId, ex);
                append(I18n.t("employee.upload.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            }
        }
        additionalFilesManager.clearPendingFiles();
        return failures;
    }

    private void applyExistingPhoto(EmployeeDto dto) {
        if (dto.getId() != null) {
            try {
                byte[] bytes = downloadProfileImage(dto.getId());
                if (bytes != null && bytes.length > 0) {
                    photoSection.showExisting(toImageDataUri(bytes));
                    return;
                }
            } catch (Exception e) {
                log.warn("Failed to download avatar for employee {}", dto.getId(), e);
            }
        }
        photoSection.showExisting(dto.getImagePath());
    }

    private static String toImageDataUri(byte[] bytes) {
        return "data:" + detectImageMime(bytes) + ";base64,"
                + java.util.Base64.getEncoder().encodeToString(bytes);
    }

    private static String detectImageMime(byte[] bytes) {
        if (bytes.length >= 4) {
            if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
                return "image/png";
            }
            if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
                return "image/jpeg";
            }
            if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8') {
                return "image/gif";
            }
        }
        return "image/jpeg";
    }

    private static TextField requiredText(String labelKey, String placeholderKey) {
        TextField field = new TextField(I18n.t(labelKey));
        field.setRequired(true);
        field.setPlaceholder(I18n.t(placeholderKey));
        field.setClearButtonVisible(true);
        return field;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
