package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.ScheduleCalculationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.LocaleAwareDateFormat;
import eu.isygoit.ui.common.dialog.NoActionDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.SchedulePaging;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.function.LongConsumer;

/**
 * The calculations submitted for a schedule, most recent first, with the import of any usable result.
 */
public final class ScheduleCalculationHistoryDialog extends NoActionDialog {

    public ScheduleCalculationHistoryDialog(List<ScheduleCalculationDto> calculations, LongConsumer onImport) {
        super(I18n.t("schedule.history.title"));
        setWidth("min(70rem, 95vw)");
        add(new Paragraph(I18n.t("schedule.history.intro")));
        if (calculations.isEmpty()) {
            add(new Span(I18n.t("schedule.history.empty")));
            return;
        }
        Grid<ScheduleCalculationDto> grid = new Grid<>(ScheduleCalculationDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(value -> format(value.submittedAt())).setHeader(I18n.t("schedule.history.submitted"))
                .setAutoWidth(true);
        grid.addColumn(value -> I18n.t("schedule.history.kind." + value.kind()))
                .setHeader(I18n.t("schedule.history.kind")).setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.label(), "")).setHeader(I18n.t("schedule.history.label"))
                .setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> Objects.toString(value.resultStatus(),
                        Objects.toString(value.status(), I18n.t("schedule.history.unavailable"))))
                .setHeader(I18n.t("schedule.history.status")).setAutoWidth(true);
        grid.addColumn(value -> format(value.importedAt())).setHeader(I18n.t("schedule.history.imported"))
                .setAutoWidth(true);
        grid.addComponentColumn(value -> {
            if (value.current() && value.importedAt() != null && !value.importable()) {
                Span current = new Span(I18n.t("schedule.history.current"));
                current.getElement().getThemeList().add("badge success");
                return current;
            }
            Button importButton = new Button(I18n.t("schedule.history.import"), VaadinIcon.DOWNLOAD.create(),
                    event -> confirm(value, onImport));
            importButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
            importButton.setEnabled(value.importable());
            return importButton;
        }).setHeader("").setAutoWidth(true);
        SchedulePaging.paginate(grid, calculations);
        add(grid);
    }

    private void confirm(ScheduleCalculationDto calculation, LongConsumer onImport) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.history.import"));
        dialog.setText(I18n.t("schedule.history.import.confirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.history.import"));
        dialog.addConfirmListener(event -> {
            close();
            onImport.accept(calculation.jobId());
        });
        dialog.open();
    }

    private static String format(Instant value) {
        return value == null ? ""
                : LocaleAwareDateFormat.format(LocalDateTime.ofInstant(value, ZoneId.systemDefault()));
    }
}
