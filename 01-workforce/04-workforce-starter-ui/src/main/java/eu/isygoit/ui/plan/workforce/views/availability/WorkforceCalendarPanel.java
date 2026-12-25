package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.WorkforceCalendarEntryDto;
import eu.isygoit.enums.CalendarEntryType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.WorkforceCalendarFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;

import java.util.Locale;
import java.util.function.Consumer;

final class WorkforceCalendarPanel extends WorkforceAvailabilityPanel<WorkforceCalendarEntryDto> {

    private final Consumer<WorkforceCalendarEntryDto> editAction;

    WorkforceCalendarPanel(WorkforceCalendarFeignService service, Runnable createAction,
            Consumer<WorkforceCalendarEntryDto> editAction) {
        super("workforce.availability.tab.calendar", "workforce.calendar.add",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                WorkforceCalendarPanel::matches, createAction,
                java.util.Map.of("type", CalendarEntryType.class),
                java.util.Map.of("type", "workforce.calendar.type"));
        this.editAction = editAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<WorkforceCalendarEntryDto> grid) {
        grid.addColumn(WorkforceCalendarEntryDto::getName)
                .setHeader(I18n.t("workforce.calendar.name")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> value.getSite() == null
                        ? I18n.t("workforce.calendar.tenant") : value.getSite().getName())
                .setHeader(I18n.t("workforce.calendar.site")).setAutoWidth(true);
        WorkforceGridColumns.tagColumn(grid, I18n.t("workforce.calendar.type"),
                WorkforceCalendarEntryDto::getType, "workforce.calendar.type");
        grid.addColumn(WorkforceCalendarEntryDto::getStartDate)
                .setHeader(I18n.t("workforce.availability.from")).setAutoWidth(true);
        grid.addColumn(WorkforceCalendarEntryDto::getEndDate)
                .setHeader(I18n.t("workforce.availability.to")).setAutoWidth(true);
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getExcludeFromPlanning())
                        ? "workforce.calendar.exclude" : "workforce.common.included"))
                .setHeader(I18n.t("workforce.calendar.exclude")).setAutoWidth(true);
        grid.addColumn(WorkforceCalendarEntryDto::getDemandMultiplier)
                .setHeader(I18n.t("workforce.calendar.multiplier")).setAutoWidth(true);
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(WorkforceCalendarEntryDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getName(), query)
                || contains(value.getSite() == null ? null : value.getSite().getName(), query)
                || contains(value.getType() == null ? null : value.getType().name(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(WorkforceCalendarEntryDto value) {
        WorkforceListCard card = new WorkforceListCard(value.getName())
                .addDetail(VaadinIcon.MAP_MARKER, I18n.t("workforce.calendar.site"),
                        value.getSite() == null ? I18n.t("workforce.calendar.tenant") : value.getSite().getName())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.period"),
                        WorkforceAvailabilityCardSupport.range(value.getStartDate(), value.getEndDate()));
        if (value.getType() != null) {
            card.addTag(WorkforceEnumTag.of(value.getType(), "workforce.calendar.type"));
        }
        boolean excluded = Boolean.TRUE.equals(value.getExcludeFromPlanning());
        card.addTag(WorkforceListCard.badge(
                I18n.t(excluded ? "workforce.calendar.exclude" : "workforce.common.included"),
                excluded ? WorkforceListCard.Tone.WARNING : WorkforceListCard.Tone.SUCCESS));
        if (value.getDemandMultiplier() != null) {
            card.addDetail(VaadinIcon.SLIDERS, I18n.t("workforce.calendar.multiplier"),
                    value.getDemandMultiplier().stripTrailingZeros().toPlainString());
        }
        return card.addActions(WorkforceAvailabilityCardSupport.action(
                "workforce.card.action.edit.tooltip", VaadinIcon.EDIT, () -> editAction.accept(value)));
    }
}
