package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.LeaveTypeDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.LeaveTypeFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;

import java.util.Locale;
import java.util.function.Consumer;

final class LeaveTypePanel extends WorkforceAvailabilityPanel<LeaveTypeDto> {

    private final Consumer<LeaveTypeDto> editAction;

    LeaveTypePanel(LeaveTypeFeignService service, Runnable createAction, Consumer<LeaveTypeDto> editAction) {
        super("workforce.availability.tab.leave-types", "workforce.leave.type.add",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                LeaveTypePanel::matches, createAction, java.util.Map.of(), java.util.Map.of());
        this.editAction = editAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<LeaveTypeDto> grid) {
        grid.addColumn(LeaveTypeDto::getCode)
                .setHeader(I18n.t("workforce.leave.type.code")).setAutoWidth(true);
        grid.addColumn(LeaveTypeDto::getName)
                .setHeader(I18n.t("workforce.leave.type.name")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getPaid())
                        ? "workforce.common.yes" : "workforce.common.no"))
                .setHeader(I18n.t("workforce.leave.type.paid")).setAutoWidth(true);
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(LeaveTypeDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getName(), query) || contains(value.getCode(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(LeaveTypeDto value) {
        WorkforceListCard card = new WorkforceListCard(value.getName())
                .addDetail(VaadinIcon.TAG, I18n.t("workforce.leave.type.code"), value.getCode());
        boolean paid = Boolean.TRUE.equals(value.getPaid());
        card.addTag(WorkforceListCard.badge(
                I18n.t("workforce.leave.type.paid") + ": "
                        + I18n.t(paid ? "workforce.common.yes" : "workforce.common.no"),
                paid ? WorkforceListCard.Tone.SUCCESS : WorkforceListCard.Tone.NEUTRAL));
        return card.addActions(WorkforceAvailabilityCardSupport.action(
                "workforce.card.action.edit.tooltip", VaadinIcon.EDIT, () -> editAction.accept(value)));
    }
}
