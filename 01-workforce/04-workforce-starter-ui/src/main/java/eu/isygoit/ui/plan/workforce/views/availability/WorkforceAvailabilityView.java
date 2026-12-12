package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.CalendarEntryType;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/availability", layout = WorkforceMainLayout.class)
@PermitAll
public class WorkforceAvailabilityView extends VerticalLayout {
    private final EmployeeAvailabilityFeignService availability;
    private final EmployeeAvailabilityBlockFeignService blocks;
    private final LeaveTypeFeignService leaveTypes;
    private final LeaveRequestFeignService leaveRequests;
    private final EmployeePreferenceFeignService preferences;
    private final WorkforceCalendarFeignService calendar;
    private final EmployeeFeignService employees;
    private final SiteFeignService sites;
    private final VerticalLayout content = new VerticalLayout();
    private int selectedTab;

    @Autowired
    public WorkforceAvailabilityView(EmployeeAvailabilityFeignService availability,
            EmployeeAvailabilityBlockFeignService blocks, LeaveTypeFeignService leaveTypes,
            LeaveRequestFeignService leaveRequests, EmployeePreferenceFeignService preferences,
            WorkforceCalendarFeignService calendar, EmployeeFeignService employees, SiteFeignService sites) {
        this.availability = availability; this.blocks = blocks; this.leaveTypes = leaveTypes;
        this.leaveRequests = leaveRequests; this.preferences = preferences; this.calendar = calendar;
        this.employees = employees; this.sites = sites;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        content.setPadding(false);
        content.setSpacing(true);
        content.setWidthFull();
        addClassName("management-view");
        addClassName("administration-view");
        PageHeader header = new PageHeader("workforce.availability.title", "workforce.availability.subtitle");
        Tabs tabs = new Tabs(tab("workforce.availability.tab.weekly"), tab("workforce.availability.tab.blocks"),
                tab("workforce.availability.tab.leave-types"), tab("workforce.availability.tab.leaves"),
                tab("workforce.availability.tab.preferences"), tab("workforce.availability.tab.calendar"));
        tabs.addClassName("administration-tabs");
        tabs.addSelectedChangeListener(e -> { selectedTab = tabs.getSelectedIndex(); renderTab(); });
        VerticalLayout panel = new VerticalLayout(tabs, content);
        panel.setPadding(false);
        panel.setSpacing(false);
        panel.setWidthFull();
        panel.addClassName("admin-panel");
        add(header, panel);
        panel.expand(content);
        renderTab();
    }

    private Tab tab(String key) { return new Tab(I18n.t(key)); }

    private String employeeLabel(EmployeeMinDto employee) {
        return employee == null ? "" : (StringUtils.hasText(employee.getFirstName()) ? employee.getFirstName() + " " : "")
                + (StringUtils.hasText(employee.getLastName()) ? employee.getLastName() : "#" + employee.getId());
    }

    private String weekdayLabel(Integer day) {
        if (day == null || day < 1 || day > 7) {
            return "-";
        }
        Locale locale = I18n.getCurrentLocale();
        return DayOfWeek.of(day).getDisplayName(TextStyle.FULL,
                locale == null ? Locale.getDefault() : locale);
    }

    private String range(Object from, Object to) {
        return Objects.toString(from, "-") + " – " + Objects.toString(to, "-");
    }

    private void renderTab() {
        content.removeAll();
        content.addClassName("workforce-availability-content");
        Div list = WorkforceListCard.collection();
        switch (selectedTab) {
            case 0 -> { content.add(toolbar("workforce.availability.add.weekly", this::openWeeklyForm), list); load(availability::findAll, list, this::availabilityCard); }
            case 1 -> { content.add(toolbar("workforce.availability.add.block", this::openBlockForm), list); load(blocks::findAll, list, this::blockCard); }
            case 2 -> { content.add(toolbar("workforce.leave.type.add", this::openLeaveTypeForm), list); load(leaveTypes::findAll, list, this::leaveTypeCard); }
            case 3 -> { content.add(toolbar("workforce.leave.add", () -> openLeaveForm(null)), list); load(leaveRequests::findAll, list, this::leaveCard); }
            case 4 -> { content.add(toolbar("workforce.preference.add", this::openPreferenceForm), list); load(preferences::findAll, list, this::preferenceCard); }
            case 5 -> { content.add(toolbar("workforce.calendar.add", this::openCalendarForm), list); load(calendar::findAll, list, this::calendarCard); }
            default -> { }
        }
    }

    private Div toolbar(String key, Runnable action) {
        Button create = new Button(I18n.t(key), VaadinIcon.PLUS.create(), event -> action.run());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div toolbar = new Div(create);
        toolbar.addClassName("workforce-list-toolbar");
        return toolbar;
    }

    private <T> void load(PageFetcher<T> fetcher, Div list, Function<T, Component> cardFactory) {
        try {
            ResponseEntity<PaginatedResponseDto<T>> response = fetcher.fetch(0, 500);
            List<T> records = response == null || response.getBody() == null || response.getBody().getContent() == null
                    ? List.of() : response.getBody().getContent();
            if (records.isEmpty()) {
                list.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                        I18n.t("workforce.common.empty.title"),
                        I18n.t("workforce.common.empty.description"), false));
                return;
            }
            records.stream().map(cardFactory).forEach(list::add);
        } catch (Exception ex) {
            log.error("Failed to load workforce availability data", ex);
            Div state = WorkforceListCard.state(VaadinIcon.WARNING,
                    I18n.t("workforce.availability.load.error"),
                    I18n.t("workforce.common.error.retry"), true);
            Button retry = new Button(I18n.t("workforce.common.retry"), VaadinIcon.REFRESH.create(),
                    event -> renderTab());
            retry.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            state.add(retry);
            list.add(state);
        }
    }

    @FunctionalInterface private interface PageFetcher<T> { ResponseEntity<PaginatedResponseDto<T>> fetch(int page, int size); }

    private Component availabilityCard(EmployeeAvailabilityDto value) {
        WorkforceListCard card = new WorkforceListCard(employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.weekday"),
                        weekdayLabel(value.getDayOfWeek()))
                .addDetail(VaadinIcon.CLOCK, I18n.t("workforce.availability.hours"),
                        range(value.getStartTime(), value.getEndTime()));
        if (value.getKind() != null) {
            card.addTag(WorkforceListCard.badge(I18n.t("workforce.availability.kind") + ": "
                    + WorkforceEnumTag.label(value.getKind(), "workforce.availability.kind"),
                    WorkforceListCard.Tone.INFO));
        }
        boolean mandatory = Boolean.TRUE.equals(value.getMandatory());
        card.addTag(WorkforceListCard.badge(
                I18n.t("workforce.availability.mandatory") + ": "
                        + I18n.t(mandatory ? "workforce.common.yes" : "workforce.common.no"),
                mandatory ? WorkforceListCard.Tone.INFO : WorkforceListCard.Tone.NEUTRAL));
        return card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                () -> openWeeklyForm(value)));
    }

    private Component blockCard(EmployeeAvailabilityBlockDto value) {
        WorkforceListCard card = new WorkforceListCard(employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.from"),
                        value.getStartsAt() == null ? null : value.getStartsAt().toString())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.to"),
                        value.getEndsAt() == null ? null : value.getEndsAt().toString());
        if (value.getKind() != null) {
            card.addTag(WorkforceListCard.badge(I18n.t("workforce.availability.kind") + ": "
                    + WorkforceEnumTag.label(value.getKind(), "workforce.availability.kind"),
                    WorkforceListCard.Tone.INFO));
        }
        boolean mandatory = Boolean.TRUE.equals(value.getMandatory());
        card.addTag(WorkforceListCard.badge(
                I18n.t("workforce.availability.mandatory") + ": "
                        + I18n.t(mandatory ? "workforce.common.yes" : "workforce.common.no"),
                mandatory ? WorkforceListCard.Tone.INFO : WorkforceListCard.Tone.NEUTRAL));
        return card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                () -> openBlockForm(value)));
    }

    private Component leaveTypeCard(LeaveTypeDto value) {
        WorkforceListCard card = new WorkforceListCard(value.getName())
                .addDetail(VaadinIcon.TAG, I18n.t("workforce.leave.type.code"), value.getCode());
        boolean paid = Boolean.TRUE.equals(value.getPaid());
        card.addTag(WorkforceListCard.badge(
                I18n.t("workforce.leave.type.paid") + ": "
                        + I18n.t(paid ? "workforce.common.yes" : "workforce.common.no"),
                paid ? WorkforceListCard.Tone.SUCCESS : WorkforceListCard.Tone.NEUTRAL));
        return card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                () -> openLeaveTypeForm(value)));
    }

    private Component leaveCard(LeaveRequestDto value) {
        WorkforceListCard card = new WorkforceListCard(employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.TAG, I18n.t("workforce.leave.type.name"),
                        value.getLeaveType() == null ? null : value.getLeaveType().getName())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.period"),
                        range(value.getStartDate(), value.getEndDate()));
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
            card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT, () -> openLeaveForm(value)),
                    action("workforce.card.action.approve.leave.tooltip", VaadinIcon.CHECK,
                            () -> transition(value, LeaveRequestStatus.APPROVED), ButtonVariant.LUMO_SUCCESS),
                    action("workforce.card.action.reject.leave.tooltip", VaadinIcon.CLOSE,
                            () -> transition(value, LeaveRequestStatus.REJECTED), ButtonVariant.LUMO_ERROR),
                    action("workforce.card.action.cancel.leave.tooltip", VaadinIcon.CLOSE,
                            () -> transition(value, LeaveRequestStatus.CANCELLED)));
        }
        return card;
    }

    private Component preferenceCard(EmployeePreferenceDto value) {
        WorkforceListCard card = new WorkforceListCard(employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.weekday"),
                        weekdayLabel(value.getDayOfWeek()))
                .addDetail(VaadinIcon.CLOCK, I18n.t("workforce.preference.shift"), value.getShiftCode())
                .addDetail(VaadinIcon.SLIDERS, I18n.t("workforce.preference.weight"),
                        String.valueOf(value.getWeight()));
        boolean avoid = Boolean.TRUE.equals(value.getAvoid());
        card.addTag(WorkforceListCard.badge(
                I18n.t(avoid ? "workforce.preference.avoid" : "workforce.common.preferred"),
                avoid ? WorkforceListCard.Tone.WARNING : WorkforceListCard.Tone.SUCCESS));
        return card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                () -> openPreferenceForm(value)));
    }

    private Component calendarCard(WorkforceCalendarEntryDto value) {
        WorkforceListCard card = new WorkforceListCard(value.getName())
                .addDetail(VaadinIcon.MAP_MARKER, I18n.t("workforce.calendar.site"),
                        value.getSite() == null ? I18n.t("workforce.calendar.tenant") : value.getSite().getName())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.period"),
                        range(value.getStartDate(), value.getEndDate()));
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
        return card.addActions(action("workforce.card.action.edit.tooltip", VaadinIcon.EDIT,
                () -> openCalendarForm(value)));
    }

    private Button action(String tooltipKey, VaadinIcon icon, Runnable run, ButtonVariant... variants) {
        Button button = WorkforceCardActions.icon(icon, tooltipKey, run);
        if (variants.length > 0) {
            button.addThemeVariants(variants);
        }
        return button;
    }

    private void transition(LeaveRequestDto request, LeaveRequestStatus status) {
        try {
            leaveRequests.transition(request.getId(), status, null);
            AppNotifications.success(I18n.t("workforce.leave.transition.success"));
            renderTab();
        } catch (Exception ex) { log.error("Leave transition failed", ex); AppNotifications.error(I18n.t("workforce.leave.transition.error")); }
    }

    private ComboBox<EmployeeMinDto> employeeSelector() {
        ComboBox<EmployeeMinDto> field = new ComboBox<>(I18n.t("workforce.availability.employee"));
        field.setItemLabelGenerator(this::employeeLabel);
        try {
            var response = employees.findAll(0, 500);
            if (response != null && response.getBody() != null) field.setItems(response.getBody().getContent());
        } catch (Exception ex) { log.warn("Could not load employee choices", ex); }
        field.setRequired(true); return field;
    }
    private ComboBox<LeaveTypeDto> leaveTypeSelector() {
        ComboBox<LeaveTypeDto> field = new ComboBox<>(I18n.t("workforce.leave.type.name"));
        field.setItemLabelGenerator(LeaveTypeDto::getName);
        try {
            var response = leaveTypes.findAll(0, 500);
            if (response != null && response.getBody() != null) field.setItems(response.getBody().getContent().stream()
                    .filter(t -> Boolean.TRUE.equals(t.getActive())).toList());
        } catch (Exception ex) { log.warn("Could not load leave type choices", ex); }
        field.setRequired(true); return field;
    }

    private void openWeeklyForm() { openWeeklyForm(null); }
    private void openWeeklyForm(EmployeeAvailabilityDto original) {
        ComboBox<EmployeeMinDto> employee = employeeSelector();
        IntegerField day = new IntegerField(I18n.t("workforce.availability.weekday")); day.setMin(1); day.setMax(7); day.setValue(1);
        TimePicker from = new TimePicker(I18n.t("workforce.availability.from")); TimePicker to = new TimePicker(I18n.t("workforce.availability.to"));
        ComboBox<AvailabilityKind> kind = enumField("workforce.availability.kind", AvailabilityKind.class);
        com.vaadin.flow.component.checkbox.Checkbox mandatory = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.availability.mandatory"));
        if (original != null) {
            selectEmployee(employee, original.getEmployee());
            day.setValue(original.getDayOfWeek()); from.setValue(original.getStartTime()); to.setValue(original.getEndTime());
            kind.setValue(original.getKind()); mandatory.setValue(Boolean.TRUE.equals(original.getMandatory()));
        }
        openForm(original == null ? "workforce.availability.add.weekly" : "workforce.common.edit",
                new VerticalLayout(employee, day, from, to, kind, mandatory), () -> {
            EmployeeAvailabilityDto dto = new EmployeeAvailabilityDto(); dto.setEmployee(employee.getValue());
            dto.setDayOfWeek(day.getValue()); dto.setStartTime(from.getValue()); dto.setEndTime(to.getValue()); dto.setKind(kind.getValue()); dto.setMandatory(mandatory.getValue());
            save(original == null ? () -> availability.create(dto) : () -> { dto.setId(original.getId()); availability.update(original.getId(), dto); });
        });
    }
    private void openBlockForm() { openBlockForm(null); }
    private void openBlockForm(EmployeeAvailabilityBlockDto original) {
        ComboBox<EmployeeMinDto> employee = employeeSelector();
        DateTimePicker from = new DateTimePicker(I18n.t("workforce.availability.from"));
        DateTimePicker to = new DateTimePicker(I18n.t("workforce.availability.to"));
        ComboBox<AvailabilityKind> kind = enumField("workforce.availability.kind", AvailabilityKind.class);
        com.vaadin.flow.component.checkbox.Checkbox mandatory = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.availability.mandatory"));
        if (original != null) {
            selectEmployee(employee, original.getEmployee());
            from.setValue(original.getStartsAt()); to.setValue(original.getEndsAt());
            kind.setValue(original.getKind()); mandatory.setValue(Boolean.TRUE.equals(original.getMandatory()));
        }
        openForm(original == null ? "workforce.availability.add.block" : "workforce.common.edit",
                new VerticalLayout(employee, from, to, kind, mandatory), () -> {
            EmployeeAvailabilityBlockDto dto = new EmployeeAvailabilityBlockDto(); dto.setEmployee(employee.getValue());
            dto.setStartsAt(from.getValue()); dto.setEndsAt(to.getValue()); dto.setKind(kind.getValue()); dto.setMandatory(mandatory.getValue());
            save(original == null ? () -> blocks.create(dto) : () -> { dto.setId(original.getId()); blocks.update(original.getId(), dto); });
        });
    }
    private void openLeaveTypeForm() { openLeaveTypeForm(null); }
    private void openLeaveTypeForm(LeaveTypeDto original) {
        TextField name = new TextField(I18n.t("workforce.leave.type.name"));
        com.vaadin.flow.component.checkbox.Checkbox paid = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.leave.type.paid"));
        if (original != null) { name.setValue(original.getName()); paid.setValue(Boolean.TRUE.equals(original.getPaid())); }
        openForm(original == null ? "workforce.leave.type.add" : "workforce.common.edit", new VerticalLayout(name, paid), () -> {
            LeaveTypeDto dto = original == null ? new LeaveTypeDto() : original;
            dto.setName(name.getValue()); dto.setPaid(paid.getValue()); dto.setActive(true);
            save(original == null ? () -> leaveTypes.create(dto) : () -> leaveTypes.update(original.getId(), dto));
        });
    }
    private void openLeaveForm(LeaveRequestDto original) {
        ComboBox<EmployeeMinDto> employee = employeeSelector(); ComboBox<LeaveTypeDto> type = leaveTypeSelector();
        DatePicker from = new DatePicker(I18n.t("workforce.availability.from")); DatePicker to = new DatePicker(I18n.t("workforce.availability.to"));
        TextArea reason = new TextArea(I18n.t("workforce.leave.reason")); reason.setMaxLength(1000);
        if (original != null) {
            selectEmployee(employee, original.getEmployee()); selectLeaveType(type, original.getLeaveType());
            from.setValue(original.getStartDate()); to.setValue(original.getEndDate()); reason.setValue(original.getReason() == null ? "" : original.getReason());
        }
        openForm(original == null ? "workforce.leave.add" : "workforce.common.edit",
                new VerticalLayout(employee, type, from, to, reason), () -> {
            LeaveRequestDto dto = new LeaveRequestDto(); dto.setEmployee(employee.getValue()); dto.setLeaveType(type.getValue());
            dto.setStartDate(from.getValue()); dto.setEndDate(to.getValue()); dto.setReason(reason.getValue());
            save(original == null ? () -> leaveRequests.create(dto) : () -> { dto.setId(original.getId()); leaveRequests.update(original.getId(), dto); });
        });
    }
    private void openPreferenceForm() { openPreferenceForm(null); }
    private void openPreferenceForm(EmployeePreferenceDto original) {
        ComboBox<EmployeeMinDto> employee = employeeSelector(); IntegerField day = new IntegerField(I18n.t("workforce.availability.weekday"));
        day.setMin(1); day.setMax(7); day.setValue(1); TextField shift = new TextField(I18n.t("workforce.preference.shift"));
        IntegerField weight = new IntegerField(I18n.t("workforce.preference.weight")); weight.setMin(1); weight.setMax(100); weight.setValue(10);
        com.vaadin.flow.component.checkbox.Checkbox avoid = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.preference.avoid"));
        if (original != null) {
            selectEmployee(employee, original.getEmployee()); day.setValue(original.getDayOfWeek());
            shift.setValue(original.getShiftCode() == null ? "" : original.getShiftCode());
            weight.setValue(original.getWeight()); avoid.setValue(Boolean.TRUE.equals(original.getAvoid()));
        }
        openForm(original == null ? "workforce.preference.add" : "workforce.common.edit",
                new VerticalLayout(employee, day, shift, weight, avoid), () -> {
            EmployeePreferenceDto dto = new EmployeePreferenceDto(); dto.setEmployee(employee.getValue()); dto.setDayOfWeek(day.getValue());
            dto.setShiftCode(shift.getValue()); dto.setWeight(weight.getValue()); dto.setAvoid(avoid.getValue()); dto.setActive(true);
            save(original == null ? () -> preferences.create(dto) : () -> { dto.setId(original.getId()); preferences.update(original.getId(), dto); });
        });
    }
    private void openCalendarForm() { openCalendarForm(null); }
    private void openCalendarForm(WorkforceCalendarEntryDto original) {
        TextField name = new TextField(I18n.t("workforce.calendar.name")); ComboBox<SiteDto> site = new ComboBox<>(I18n.t("workforce.calendar.site"));
        site.setItemLabelGenerator(SiteDto::getName);
        try { var response = sites.findAll(0, 500); if (response != null && response.getBody() != null) site.setItems(response.getBody().getContent()); }
        catch (Exception ex) { log.warn("Could not load sites", ex); }
        ComboBox<CalendarEntryType> type = enumField("workforce.calendar.type", CalendarEntryType.class);
        DatePicker from = new DatePicker(I18n.t("workforce.availability.from")); DatePicker to = new DatePicker(I18n.t("workforce.availability.to"));
        com.vaadin.flow.component.checkbox.Checkbox exclude = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.calendar.exclude"));
        exclude.setValue(true); TextField multiplier = new TextField(I18n.t("workforce.calendar.multiplier"));
        if (original != null) {
            name.setValue(original.getName()); selectSite(site, original.getSite()); type.setValue(original.getType());
            from.setValue(original.getStartDate()); to.setValue(original.getEndDate());
            exclude.setValue(Boolean.TRUE.equals(original.getExcludeFromPlanning()));
            if (original.getDemandMultiplier() != null) multiplier.setValue(original.getDemandMultiplier().toPlainString());
        }
        openForm(original == null ? "workforce.calendar.add" : "workforce.common.edit",
                new VerticalLayout(name, site, type, from, to, exclude, multiplier), () -> {
            WorkforceCalendarEntryDto dto = new WorkforceCalendarEntryDto(); dto.setName(name.getValue()); dto.setSite(site.getValue());
            dto.setType(type.getValue()); dto.setStartDate(from.getValue()); dto.setEndDate(to.getValue()); dto.setExcludeFromPlanning(exclude.getValue());
            if (StringUtils.hasText(multiplier.getValue())) {
                try { dto.setDemandMultiplier(new BigDecimal(multiplier.getValue().trim())); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Invalid demand multiplier.", ex); }
            }
            save(original == null ? () -> calendar.create(dto) : () -> { dto.setId(original.getId()); calendar.update(original.getId(), dto); });
        });
    }
    private void selectEmployee(ComboBox<EmployeeMinDto> field, EmployeeMinDto value) {
        if (value != null && field.getListDataView() != null)
            field.getListDataView().getItems().filter(item -> item.getId().equals(value.getId())).findFirst().ifPresent(field::setValue);
    }
    private void selectLeaveType(ComboBox<LeaveTypeDto> field, LeaveTypeDto value) {
        if (value != null && field.getListDataView() != null)
            field.getListDataView().getItems().filter(item -> item.getId().equals(value.getId())).findFirst().ifPresent(field::setValue);
    }
    private void selectSite(ComboBox<SiteDto> field, SiteDto value) {
        if (value != null && field.getListDataView() != null)
            field.getListDataView().getItems().filter(item -> item.getId().equals(value.getId())).findFirst().ifPresent(field::setValue);
    }
    private void save(Runnable operation) {
        operation.run();
        renderTab();
    }
    private <E extends Enum<E>> ComboBox<E> enumField(String prefix, Class<E> enumType) {
        ComboBox<E> field = new ComboBox<>(I18n.t(prefix));
        field.setItems(enumType.getEnumConstants());
        field.setItemLabelGenerator(value -> I18n.t(prefix + "." + value.name().toLowerCase()));
        field.setRequired(true); return field;
    }
    private void openForm(String titleKey, Component fields, Runnable saveAction) {
        new AvailabilityFormDialog(I18n.t(titleKey), fields, saveAction).open();
    }

    private final class AvailabilityFormDialog extends AbstractEditionDialog {
        private final Runnable saveAction;

        private AvailabilityFormDialog(String title, Component fields, Runnable saveAction) {
            super(title);
            this.saveAction = saveAction;
            addContent(fields);
        }

        @Override
        protected boolean onOk() {
            try {
                saveAction.run();
                AppNotifications.success(I18n.t("workforce.common.saved"));
                return true;
            } catch (Exception ex) {
                log.warn("Unable to save Workforce availability record", ex);
                AppNotifications.error(I18n.t("workforce.common.save.error"));
                return false;
            }
        }
    }
}
