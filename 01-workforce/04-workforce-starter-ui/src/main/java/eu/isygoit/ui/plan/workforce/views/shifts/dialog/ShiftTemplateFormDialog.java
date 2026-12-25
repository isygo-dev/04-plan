package eu.isygoit.ui.plan.workforce.views.shifts.dialog;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ShiftBreakDto;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.shifts.ShiftTemplateView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public final class ShiftTemplateFormDialog extends AbstractEditionDialog {
    private final ShiftTemplateView parent;
    private final ShiftTemplateFeignService service;
    private final ShiftTemplateDto original;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final TextField name = new TextField();
    private final ComboBox<ShiftCategory> category = new ComboBox<>();
    private final TimePicker start = new TimePicker();
    private final TimePicker end = new TimePicker();
    private final IntegerField pause = new IntegerField();
    private final Checkbox active = new Checkbox();
    private final VerticalLayout breaksBox = new VerticalLayout();
    private final Button addBreak = new Button();
    private final List<BreakRow> breakRows = new ArrayList<>();
    private boolean referencesLoaded;

    public ShiftTemplateFormDialog(ShiftTemplateView parent, ShiftTemplateFeignService service, SiteFeignService sites,
                            ShiftTemplateDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "shiftTemplate.dialog.create" : "shiftTemplate.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("shiftTemplate.dialog.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadSites(sites);
        fillForm();
    }

    private FormLayout buildForm() {
        name.setLabel(I18n.t("shiftTemplate.field.name"));
        name.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        name.setRequired(true);
        site.setLabel(I18n.t("shiftTemplate.field.site"));
        site.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        site.setRequired(true);
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        category.setLabel(I18n.t("shiftTemplate.field.category"));
        category.setTooltipText(I18n.t("shiftTemplate.dialog.tooltip.category"));
        category.setItems(ShiftCategory.values());
        category.setItemLabelGenerator(value -> I18n.t("shiftTemplate.category." + value.name().toLowerCase()));
        start.setLabel(I18n.t("shiftTemplate.field.start"));
        start.setTooltipText(I18n.t("shiftTemplate.dialog.tooltip.start"));
        end.setLabel(I18n.t("shiftTemplate.field.end"));
        end.setTooltipText(I18n.t("shiftTemplate.dialog.tooltip.end"));
        pause.setLabel(I18n.t("shiftTemplate.field.pause"));
        pause.setTooltipText(I18n.t("shiftTemplate.dialog.tooltip.pause"));
        pause.setMin(0);
        pause.setStepButtonsVisible(true);
        active.setLabel(I18n.t("shiftTemplate.field.active"));
        active.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));
        addBreak.setText(I18n.t("shiftTemplate.breaks.add"));
        addBreak.setIcon(VaadinIcon.PLUS.create());
        addBreak.addClickListener(event -> addBreakRow(null, null));
        Span breaksLabel = new Span(I18n.t("shiftTemplate.field.breaks"));
        breaksLabel.getStyle().set("font-weight", "600");
        Span breaksHint = new Span(I18n.t("shiftTemplate.breaks.hint"));
        breaksHint.getStyle().set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");
        breaksBox.setPadding(false);
        breaksBox.setSpacing(false);
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(name, site, category, start, end, pause, active);
        VerticalLayout breaksSection = new VerticalLayout(breaksLabel, breaksHint, breaksBox, addBreak);
        breaksSection.setPadding(false);
        breaksSection.setSpacing(false);
        form.add(breaksSection);
        form.setColspan(breaksSection, 2);
        return form;
    }

    /** Adds an editable break row (start time, end time, remove button). */
    private void addBreakRow(LocalTime from, LocalTime to) {
        TimePicker breakStart = new TimePicker(I18n.t("shiftTemplate.breaks.start"));
        TimePicker breakEnd = new TimePicker(I18n.t("shiftTemplate.breaks.end"));
        breakStart.setValue(from);
        breakEnd.setValue(to);
        breakStart.addValueChangeListener(event -> refreshPauseFromBreaks());
        breakEnd.addValueChangeListener(event -> refreshPauseFromBreaks());
        Button remove = new Button(VaadinIcon.TRASH.create());
        remove.setTooltipText(I18n.t("shiftTemplate.breaks.remove"));
        HorizontalLayout row = new HorizontalLayout(breakStart, breakEnd, remove);
        row.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.END);
        BreakRow entry = new BreakRow(breakStart, breakEnd, row);
        remove.addClickListener(event -> {
            breakRows.remove(entry);
            breaksBox.remove(row);
            refreshPauseFromBreaks();
        });
        breakRows.add(entry);
        breaksBox.add(row);
        refreshPauseFromBreaks();
    }

    /** With scheduled breaks the pause is their total (read-only); otherwise it is typed as a duration. */
    private void refreshPauseFromBreaks() {
        boolean scheduled = !breakRows.isEmpty();
        pause.setReadOnly(scheduled);
        if (scheduled) {
            int total = 0;
            for (BreakRow row : breakRows) {
                if (row.start().getValue() != null && row.end().getValue() != null) {
                    int minutes = (int) Duration.between(row.start().getValue(), row.end().getValue()).toMinutes();
                    total += minutes < 0 ? minutes + 24 * 60 : minutes;
                }
            }
            pause.setValue(total);
        }
    }

    private record BreakRow(TimePicker start, TimePicker end, HorizontalLayout row) {
    }

    private void loadSites(SiteFeignService siteService) {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = siteService.findAll(0, 1000);
            if (response == null || response.getBody() == null || response.getBody().getContent() == null) {
                throw new IllegalStateException("No site response");
            }
            site.setItems(response.getBody().getContent().stream().filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            referencesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load shift template sites", ex);
            AppNotifications.error(I18n.t("shiftTemplate.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    private void fillForm() {
        if (original == null) {
            category.setValue(ShiftCategory.DAY);
            pause.setValue(0);
            active.setValue(true);
            return;
        }
        name.setValue(nvl(original.getName()));
        site.setValue(original.getSite());
        category.setValue(original.getCategory());
        start.setValue(original.getStartTime());
        end.setValue(original.getEndTime());
        pause.setValue(original.getPauseMinutes() == null ? 0 : original.getPauseMinutes());
        if (original.getBreaks() != null) {
            original.getBreaks().forEach(value -> addBreakRow(value.getStartTime(), value.getEndTime()));
        }
        active.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || site.getValue() == null || start.getValue() == null || end.getValue() == null
                || category.getValue() == null || name.getValue().isBlank()) {
            append(I18n.t("shiftTemplate.error.required"));
            return false;
        }
        int gross = (int) Duration.between(start.getValue(), end.getValue()).toMinutes();
        if (gross <= 0) gross += 24 * 60;
        int pauseMinutes = pause.getValue() == null ? 0 : pause.getValue();
        if (pauseMinutes < 0 || pauseMinutes >= gross) {
            append(I18n.t("shiftTemplate.error.pause"));
            return false;
        }
        ShiftTemplateDto dto = original == null ? new ShiftTemplateDto() : original;
        dto.setSite(site.getValue());
        dto.setName(name.getValue().trim());
        dto.setCategory(category.getValue());
        dto.setStartTime(start.getValue());
        dto.setEndTime(end.getValue());
        dto.setPauseMinutes(pauseMinutes);
        List<ShiftBreakDto> breaks = new ArrayList<>();
        for (BreakRow row : breakRows) {
            if (row.start().getValue() == null || row.end().getValue() == null) {
                append(I18n.t("shiftTemplate.error.breaks"));
                return false;
            }
            breaks.add(new ShiftBreakDto(row.start().getValue(), row.end().getValue()));
        }
        dto.setBreaks(breaks);
        dto.setNetDurationMinutes(gross - pauseMinutes);
        dto.setActive(active.getValue());
        parent.showLoading(true);
        try {
            ResponseEntity<ShiftTemplateDto> response = original == null ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("shiftTemplate.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("shiftTemplate.dialog.save.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save shift template", ex);
            append(I18n.t("shiftTemplate.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }

    private static String nvl(String value) { return value == null ? "" : value; }
}
