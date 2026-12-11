package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.dialog.DialogLayout;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;

public class ScheduleCreateDialog extends AbstractEditionDialog {
    private final ScheduleFeignService service;
    private final ComboBox<SiteDto> site = new ComboBox<>(I18n.t("schedule.field.site"));
    private final ComboBox<RuleSetDto> ruleSet = new ComboBox<>(I18n.t("schedule.field.ruleSet"));
    private final DatePicker start = new DatePicker(I18n.t("schedule.field.startDate"));
    private final DatePicker end = new DatePicker(I18n.t("schedule.field.endDate"));

    public ScheduleCreateDialog(ScheduleFeignService service, SiteFeignService sites,
                                RuleSetFeignService ruleSets, Runnable onSuccess) {
        super(I18n.t("schedule.create.title"), onSuccess);
        this.service = service;
        setOkButtonText(I18n.t("schedule.action.create"));
        setCancelButtonText(I18n.t("schedule.action.close"));
        DialogLayout.size(this, DialogLayout.WIDTH_M);
        site.setItemLabelGenerator(SiteDto::getName);
        site.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        site.setItems(fetchSites(sites));
        ruleSet.setItemLabelGenerator(RuleSetDto::getName);
        ruleSet.setTooltipText(I18n.t("workforce.dialog.tooltip.ruleSet"));
        ruleSet.setItems(fetchRuleSets(ruleSets));
        start.setTooltipText(I18n.t("schedule.dialog.tooltip.startDate"));
        end.setTooltipText(I18n.t("schedule.dialog.tooltip.endDate"));
        start.setValue(LocalDate.now());
        end.setValue(LocalDate.now().plusDays(6));
        var form = DialogLayout.responsiveForm();
        form.add(site, ruleSet, start, end);
        addContent(form);
    }

    @Override
    protected boolean onOk() {
        if (site.getValue() == null || ruleSet.getValue() == null
                || start.getValue() == null || end.getValue() == null) {
            append(I18n.t("schedule.form.required"));
            return false;
        }
        try {
            service.create(new ScheduleCreateRequest(site.getValue().getId(), ruleSet.getValue().getId(),
                    start.getValue(), end.getValue()));
            return true;
        } catch (RuntimeException exception) {
            append(I18n.t("schedule.action.failed"));
            return false;
        }
    }

    private List<SiteDto> fetchSites(SiteFeignService sites) {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = sites.findAll(0, 500);
            PaginatedResponseDto<SiteDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .toList();
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private List<RuleSetDto> fetchRuleSets(RuleSetFeignService ruleSets) {
        try {
            ResponseEntity<PaginatedResponseDto<RuleSetDto>> response = ruleSets.findAll(0, 500);
            PaginatedResponseDto<RuleSetDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .toList();
        } catch (RuntimeException exception) {
            return List.of();
        }
    }
}
