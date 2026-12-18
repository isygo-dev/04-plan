package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.dialog.DialogLayout;

public class ScheduleOptionsDialog extends AbstractEditionDialog {
    private final ScheduleFeignService service;
    private final ScheduleDto schedule;
    private final ComboBox<String> engine = new ComboBox<>(I18n.t("schedule.options.engine"));
    private final NumberField seconds = new NumberField(I18n.t("schedule.options.maxTime"));
    private final TextField seed = new TextField(I18n.t("schedule.options.seed"));
    private final com.vaadin.flow.component.checkbox.Checkbox allowUncovered =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.allowUncovered"));

    public ScheduleOptionsDialog(ScheduleFeignService service, ScheduleDto schedule, Runnable onSuccess) {
        super(I18n.t("schedule.options.title"), onSuccess);
        this.service = service;
        this.schedule = schedule;
        setOkButtonText(I18n.t("schedule.action.save"));
        setCancelButtonText(I18n.t("schedule.action.close"));
        DialogLayout.size(this, DialogLayout.WIDTH_M);
        engine.setItems("cp_sat", "timefold", "auto");
        engine.setTooltipText(I18n.t("schedule.dialog.tooltip.engine"));
        engine.setValue(schedule.engine());
        seconds.setTooltipText(I18n.t("schedule.dialog.tooltip.maxTime"));
        seconds.setMin(1);
        seconds.setMax(3600);
        seconds.setStep(1);
        seconds.setValue(schedule.maxTimeSeconds().doubleValue());
        seed.setTooltipText(I18n.t("schedule.dialog.tooltip.seed"));
        seed.setValue(String.valueOf(schedule.seed()));
        var form = DialogLayout.responsiveForm();
        allowUncovered.setTooltipText(I18n.t("schedule.dialog.tooltip.allowUncovered"));
        allowUncovered.setValue(Boolean.TRUE.equals(schedule.allowUncoveredNeeds()));
        form.add(engine, seconds, seed, allowUncovered);
        addContent(form);
    }

    @Override
    protected boolean onOk() {
        try {
            if (engine.getValue() == null || seconds.getValue() == null
                    || seconds.getValue() != Math.rint(seconds.getValue())) {
                append(I18n.t("schedule.action.failed"));
                return false;
            }
            long seedValue = Long.parseLong(seed.getValue());
            service.updateOptions(schedule.id(), new ScheduleOptionsDto(engine.getValue(),
                    seconds.getValue().intValue(), seedValue, allowUncovered.getValue()));
            return true;
        } catch (RuntimeException exception) {
            append(I18n.t("schedule.action.failed"));
            return false;
        }
    }
}
