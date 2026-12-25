package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.LeaveRequestDto;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.LeaveRequestFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class LeaveRequestPanel extends WorkforceAvailabilityPanel<LeaveRequestDto> {

    private final Consumer<LeaveRequestDto> editAction;
    private final BiConsumer<LeaveRequestDto, LeaveRequestStatus> transitionAction;

    LeaveRequestPanel(LeaveRequestFeignService service, Runnable createAction,
            Consumer<LeaveRequestDto> editAction,
            BiConsumer<LeaveRequestDto, LeaveRequestStatus> transitionAction) {
        super("workforce.availability.tab.leaves", "workforce.leave.add",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                LeaveRequestPanel::matches, createAction,
                java.util.Map.of("status", LeaveRequestStatus.class),
                java.util.Map.of("status", "workforce.leave.status"));
        this.editAction = editAction;
        this.transitionAction = transitionAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<LeaveRequestDto> grid) {
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .setHeader(I18n.t("workforce.availability.employee")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> value.getLeaveType() == null ? "" : value.getLeaveType().getName())
                .setHeader(I18n.t("workforce.leave.type.name")).setAutoWidth(true);
        grid.addColumn(LeaveRequestDto::getStartDate)
                .setHeader(I18n.t("workforce.availability.from")).setAutoWidth(true);
        grid.addColumn(LeaveRequestDto::getEndDate)
                .setHeader(I18n.t("workforce.availability.to")).setAutoWidth(true);
        WorkforceGridColumns.tagColumn(grid, I18n.t("workforce.leave.status"),
                LeaveRequestDto::getStatus, "workforce.leave.status");
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(LeaveRequestDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()).toLowerCase(Locale.ROOT)
                .contains(query)
                || contains(value.getCode(), query)
                || contains(value.getLeaveType() == null ? null : value.getLeaveType().getName(), query)
                || contains(value.getReason(), query)
                || contains(value.getStatus() == null ? null : value.getStatus().name(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(LeaveRequestDto value) {
        WorkforceListCard card = new WorkforceListCard(
                WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.TAG, I18n.t("workforce.leave.type.name"),
                        value.getLeaveType() == null ? null : value.getLeaveType().getName())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.period"),
                        WorkforceAvailabilityCardSupport.range(value.getStartDate(), value.getEndDate()));
        if (value.getStatus() != null) {
            card.addTag(WorkforceEnumTag.of(value.getStatus(), "workforce.leave.status"));
        }
        if (StringUtils.hasText(value.getCode())) {
            card.addDetail(VaadinIcon.TAG, I18n.t("workforce.leave.code"), value.getCode());
        }
        String history = value.getHistory() == null ? "" : value.getHistory().stream()
                .map(item -> item.getToStatus() + " · " + item.getChangedBy() + " · " + item.getChangedAt())
                .reduce((first, next) -> first + " | " + next).orElse("");
        if (StringUtils.hasText(history)) {
            card.addDetail(VaadinIcon.CLOCK, I18n.t("workforce.leave.history"), history);
        }
        if (value.getStatus() == LeaveRequestStatus.REQUESTED) {
            card.addActions(
                    WorkforceAvailabilityCardSupport.action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                            () -> editAction.accept(value)),
                    WorkforceAvailabilityCardSupport.action("workforce.card.action.approve.leave.tooltip",
                            VaadinIcon.CHECK, () -> transitionAction.accept(value, LeaveRequestStatus.APPROVED),
                            ButtonVariant.LUMO_SUCCESS),
                    WorkforceAvailabilityCardSupport.action("workforce.card.action.reject.leave.tooltip",
                            VaadinIcon.CLOSE, () -> transitionAction.accept(value, LeaveRequestStatus.REJECTED),
                            ButtonVariant.LUMO_ERROR),
                    WorkforceAvailabilityCardSupport.action("workforce.card.action.cancel.leave.tooltip",
                            VaadinIcon.CLOSE, () -> transitionAction.accept(value, LeaveRequestStatus.CANCELLED)));
        }
        return card;
    }
}
