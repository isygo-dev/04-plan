package eu.isygoit.ui.plan.aps.views.projects.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.projects.ProjectView;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Create / edit a production project. The site list comes from Workforce (the owner of the sites).
 */
@Slf4j
public final class ProjectFormDialog extends AbstractEditionDialog {

    private final ProjectView parent;
    private final ProjectFeignService service;
    private final ProjectDto original;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final TextField code = new TextField();
    private final TextField name = new TextField();
    private final ComboBox<ProductionPriority> priority = new ComboBox<>();
    private final DatePicker dueDate = new DatePicker();
    private final TextField color = new TextField();
    private final Span colorPreview = new Span();
    private final TextArea description = new TextArea();
    private final Checkbox active = new Checkbox();
    private boolean referencesLoaded;

    public ProjectFormDialog(ProjectView parent, ProjectFeignService service, SiteFeignService siteService,
                      ProjectDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "aps.project.dialog.create" : "aps.project.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("aps.project.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadSites(siteService);
        fillForm();
    }

    private FormLayout buildForm() {
        site.setLabel(I18n.t("aps.project.field.site"));
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        site.setRequiredIndicatorVisible(true);
        code.setLabel(I18n.t("aps.project.field.code"));
        code.setReadOnly(true);
        name.setLabel(I18n.t("aps.project.field.name"));
        name.setRequiredIndicatorVisible(true);
        name.setMaxLength(100);
        priority.setLabel(I18n.t("aps.project.field.priority"));
        priority.setItems(ProductionPriority.values());
        priority.setItemLabelGenerator(value -> I18n.t("aps.priority." + value.name()));
        priority.setRequiredIndicatorVisible(true);
        dueDate.setLabel(I18n.t("aps.project.field.dueDate"));
        color.setLabel(I18n.t("aps.project.field.color"));
        color.setPlaceholder("#1F77B4");
        color.setMaxLength(7);
        color.setPattern("^#[0-9A-Fa-f]{6}$");
        colorPreview.getStyle().set("display", "inline-block").set("width", "1.4em").set("height", "1.4em")
                .set("border-radius", "50%").set("border", "1px solid var(--lumo-contrast-30pct)");
        color.setSuffixComponent(colorPreview);
        color.addValueChangeListener(event -> updateColorPreview());
        description.setLabel(I18n.t("aps.project.field.description"));
        description.setMaxLength(500);
        active.setLabel(I18n.t("aps.project.field.active"));

        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(site, code, name,
                ApsFieldHelp.of(priority, I18n.t("aps.project.help.priority")),
                ApsFieldHelp.of(dueDate, I18n.t("aps.project.help.dueDate")),
                ApsFieldHelp.of(color, I18n.t("aps.project.help.color")),
                description, active);
        form.setColspan(description, 2);
        return form;
    }

    private void updateColorPreview() {
        String value = color.getValue();
        boolean valid = value != null && value.matches("^#[0-9A-Fa-f]{6}$");
        colorPreview.getStyle().set("background", valid ? value : "transparent");
    }

    private void loadSites(SiteFeignService siteService) {
        try {
            ResponseEntity<List<SiteDto>> response = siteService.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No site response");
            }
            List<SiteDto> available = new ArrayList<>(response.getBody().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null && original.getSiteId() != null && available.stream()
                    .noneMatch(value -> Objects.equals(value.getId(), original.getSiteId()))) {
                SiteDto inactiveSite = new SiteDto();
                inactiveSite.setId(original.getSiteId());
                inactiveSite.setCode(original.getSiteCode());
                inactiveSite.setName(original.getSiteName());
                inactiveSite.setActive(Boolean.FALSE);
                available.add(inactiveSite);
            }
            site.setItems(available);
            referencesLoaded = true;
            if (available.isEmpty()) {
                AppNotifications.error(I18n.t("aps.site.none.active"));
            }
        } catch (Exception exception) {
            log.error("Failed to load the Workforce sites", exception);
            append(I18n.t("aps.references.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private void fillForm() {
        if (original == null) {
            active.setValue(true);
            priority.setValue(ProductionPriority.NORMAL);
            return;
        }
        if (referencesLoaded) {
            site.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getSiteId()))
                    .findFirst().ifPresent(site::setValue);
        }
        code.setValue(original.getCode() == null ? "" : original.getCode());
        name.setValue(original.getName() == null ? "" : original.getName());
        priority.setValue(original.getPriority());
        dueDate.setValue(original.getDueDate());
        color.setValue(original.getColor() == null ? "" : original.getColor());
        description.setValue(original.getDescription() == null ? "" : original.getDescription());
        active.setValue(Boolean.TRUE.equals(original.getActive()));
        updateColorPreview();
    }

    private ProjectDto toDto() {
        ProjectDto dto = new ProjectDto();
        if (original != null) {
            dto.setId(original.getId());
            dto.setCode(original.getCode());
        }
        dto.setSiteId(site.getValue().getId());
        dto.setSiteCode(site.getValue().getCode());
        dto.setSiteName(site.getValue().getName());
        dto.setName(name.getValue().trim());
        dto.setPriority(priority.getValue());
        dto.setDueDate(dueDate.getValue());
        dto.setColor(color.getValue() == null || color.getValue().isBlank() ? null : color.getValue().trim());
        dto.setDescription(description.getValue() == null || description.getValue().isBlank()
                ? null : description.getValue().trim());
        dto.setActive(active.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || site.getValue() == null || name.getValue() == null || name.getValue().isBlank()
                || priority.getValue() == null) {
            append(I18n.t("aps.project.error.required"));
            return false;
        }
        if (color.getValue() != null && !color.getValue().isBlank() && color.isInvalid()) {
            append(I18n.t("aps.project.error.color"));
            return false;
        }
        parent.showLoading(true);
        try {
            ProjectDto dto = toDto();
            ResponseEntity<ProjectDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.project.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.project.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save the project", exception);
            append(I18n.t("aps.project.dialog.save.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }
}
