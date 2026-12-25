package eu.isygoit.ui.plan.workforce.views.coverage.dialog;

import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import eu.isygoit.dto.data.CoverageWeekDeriveDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.CoverageRequirementFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class CoverageWeekDeriveDialog extends AbstractEditionDialog {
    private final CoverageRequirementFeignService service;
    private final DatePicker sourceWeekStart = new DatePicker();
    private final DatePicker targetStart = new DatePicker();
    private final DatePicker targetEnd = new DatePicker();

    public CoverageWeekDeriveDialog(CoverageRequirementFeignService service, Runnable onSuccess) {
        super(I18n.t("coverage.derive.title"), onSuccess);
        this.service = service;
        setOkButtonText(I18n.t("coverage.derive.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        sourceWeekStart.setLabel(I18n.t("coverage.derive.sourceWeek"));
        sourceWeekStart.setTooltipText(I18n.t("coverage.derive.tooltip.sourceWeek"));
        targetStart.setLabel(I18n.t("coverage.derive.targetStart"));
        targetStart.setTooltipText(I18n.t("coverage.derive.tooltip.targetStart"));
        targetEnd.setLabel(I18n.t("coverage.derive.targetEnd"));
        targetEnd.setTooltipText(I18n.t("coverage.derive.tooltip.targetEnd"));
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(sourceWeekStart, targetStart, targetEnd);
        addContent(form);
    }

    @Override
    protected boolean onOk() {
        if (sourceWeekStart.getValue() == null || targetStart.getValue() == null || targetEnd.getValue() == null
                || targetEnd.getValue().isBefore(targetStart.getValue())) {
            append(I18n.t("coverage.error.period"));
            return false;
        }
        try {
            var created = service.deriveWeek(new CoverageWeekDeriveDto(
                    sourceWeekStart.getValue(), targetStart.getValue(), targetEnd.getValue()));
            append(I18n.t("coverage.derive.success", String.valueOf(created == null ? 0 : created.size())));
            return true;
        } catch (Exception ex) {
            log.error("Failed to derive coverage week", ex);
            append(I18n.t("coverage.derive.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        }
    }
}
