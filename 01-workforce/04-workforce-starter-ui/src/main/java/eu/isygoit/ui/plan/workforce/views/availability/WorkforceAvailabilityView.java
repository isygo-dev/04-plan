package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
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
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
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
    private final Grid<EmployeeAvailabilityDto> availabilityGrid = new Grid<>(EmployeeAvailabilityDto.class, false);
    private final Grid<EmployeeAvailabilityBlockDto> blockGrid = new Grid<>(EmployeeAvailabilityBlockDto.class, false);
    private final Grid<LeaveTypeDto> typeGrid = new Grid<>(LeaveTypeDto.class, false);
    private final Grid<LeaveRequestDto> leaveGrid = new Grid<>(LeaveRequestDto.class, false);
    private final Grid<EmployeePreferenceDto> preferenceGrid = new Grid<>(EmployeePreferenceDto.class, false);
    private final Grid<WorkforceCalendarEntryDto> calendarGrid = new Grid<>(WorkforceCalendarEntryDto.class, false);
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
        addClassName("management-view");
        addClassName("administration-view");
        PageHeader header = new PageHeader("workforce.availability.title", "workforce.availability.subtitle");
        Tabs tabs = new Tabs(tab("workforce.availability.tab.weekly"), tab("workforce.availability.tab.blocks"),
                tab("workforce.availability.tab.leave-types"), tab("workforce.availability.tab.leaves"),
                tab("workforce.availability.tab.preferences"), tab("workforce.availability.tab.calendar"));
        tabs.addSelectedChangeListener(e -> { selectedTab = tabs.getSelectedIndex(); renderTab(); });
        VerticalLayout panel = new VerticalLayout(tabs, content);
        panel.setPadding(false);
        panel.setSpacing(false);
        panel.setWidthFull();
        panel.addClassName("admin-panel");
        add(header, panel);
        panel.expand(content);
        configureGrids();
        renderTab();
    }

    private Tab tab(String key) { return new Tab(I18n.t(key)); }

    private void configureGrids() {
        availabilityGrid.addColumn(EmployeeAvailabilityDto::getId).setHeader("#");
        availabilityGrid.addColumn(v -> employeeLabel(v.getEmployee())).setHeader(I18n.t("workforce.availability.employee"));
        availabilityGrid.addColumn(EmployeeAvailabilityDto::getDayOfWeek).setHeader(I18n.t("workforce.availability.weekday"));
        availabilityGrid.addColumn(v -> v.getStartTime() + " – " + v.getEndTime()).setHeader(I18n.t("workforce.availability.hours"));
        availabilityGrid.addColumn(v -> v.getKind() == null ? "" : I18n.t("workforce.availability.kind." + v.getKind().name().toLowerCase())).setHeader(I18n.t("workforce.availability.kind"));
        availabilityGrid.addColumn(v -> Boolean.TRUE.equals(v.getMandatory()) ? I18n.t("workforce.common.yes") : I18n.t("workforce.common.no")).setHeader(I18n.t("workforce.availability.mandatory"));
        blockGrid.addColumn(EmployeeAvailabilityBlockDto::getId).setHeader("#");
        blockGrid.addColumn(v -> employeeLabel(v.getEmployee())).setHeader(I18n.t("workforce.availability.employee"));
        blockGrid.addColumn(EmployeeAvailabilityBlockDto::getStartsAt).setHeader(I18n.t("workforce.availability.from"));
        blockGrid.addColumn(EmployeeAvailabilityBlockDto::getEndsAt).setHeader(I18n.t("workforce.availability.to"));
        blockGrid.addColumn(v -> v.getKind() == null ? "" : I18n.t("workforce.availability.kind." + v.getKind().name().toLowerCase())).setHeader(I18n.t("workforce.availability.kind"));
        typeGrid.addColumn(LeaveTypeDto::getCode).setHeader(I18n.t("workforce.leave.type.code"));
        typeGrid.addColumn(LeaveTypeDto::getName).setHeader(I18n.t("workforce.leave.type.name"));
        typeGrid.addColumn(v -> Boolean.TRUE.equals(v.getPaid()) ? I18n.t("workforce.common.yes") : I18n.t("workforce.common.no")).setHeader(I18n.t("workforce.leave.type.paid"));
        leaveGrid.addColumn(LeaveRequestDto::getCode).setHeader(I18n.t("workforce.leave.code"));
        leaveGrid.addColumn(v -> employeeLabel(v.getEmployee())).setHeader(I18n.t("workforce.availability.employee"));
        leaveGrid.addColumn(v -> v.getLeaveType() == null ? "" : v.getLeaveType().getName()).setHeader(I18n.t("workforce.leave.type.name"));
        leaveGrid.addColumn(v -> v.getStartDate() + " – " + v.getEndDate()).setHeader(I18n.t("workforce.availability.period"));
        leaveGrid.addColumn(v -> v.getStatus() == null ? "" : I18n.t("workforce.leave.status." + v.getStatus().name().toLowerCase())).setHeader(I18n.t("workforce.leave.status"));
        leaveGrid.addColumn(v -> v.getHistory() == null ? "" : v.getHistory().stream()
                .map(item -> item.getToStatus() + " · " + item.getChangedBy() + " · " + item.getChangedAt())
                .reduce((a, b) -> a + " | " + b).orElse(""))
                .setHeader(I18n.t("workforce.leave.history")).setAutoWidth(true);
        preferenceGrid.addColumn(EmployeePreferenceDto::getId).setHeader("#");
        preferenceGrid.addColumn(v -> employeeLabel(v.getEmployee())).setHeader(I18n.t("workforce.availability.employee"));
        preferenceGrid.addColumn(EmployeePreferenceDto::getDayOfWeek).setHeader(I18n.t("workforce.availability.weekday"));
        preferenceGrid.addColumn(EmployeePreferenceDto::getShiftCode).setHeader(I18n.t("workforce.preference.shift"));
        preferenceGrid.addColumn(EmployeePreferenceDto::getWeight).setHeader(I18n.t("workforce.preference.weight"));
        calendarGrid.addColumn(WorkforceCalendarEntryDto::getName).setHeader(I18n.t("workforce.calendar.name"));
        calendarGrid.addColumn(v -> v.getType() == null ? "" : I18n.t("workforce.calendar.type." + v.getType().name().toLowerCase())).setHeader(I18n.t("workforce.calendar.type"));
        calendarGrid.addColumn(v -> v.getSite() == null ? I18n.t("workforce.calendar.tenant") : v.getSite().getName()).setHeader(I18n.t("workforce.calendar.site"));
        calendarGrid.addColumn(v -> v.getStartDate() + " – " + v.getEndDate()).setHeader(I18n.t("workforce.availability.period"));
        availabilityGrid.addComponentColumn(v -> action("workforce.common.edit", () -> openWeeklyForm(v))).setHeader("");
        blockGrid.addComponentColumn(v -> action("workforce.common.edit", () -> openBlockForm(v))).setHeader("");
        typeGrid.addComponentColumn(v -> action("workforce.common.edit", () -> openLeaveTypeForm(v))).setHeader("");
        leaveGrid.addComponentColumn(v -> {
            HorizontalLayout actions = new HorizontalLayout();
            if (v.getStatus() == LeaveRequestStatus.REQUESTED) {
                actions.add(action("workforce.common.edit", () -> openLeaveForm(v)),
                        action("workforce.leave.approve", () -> transition(v, LeaveRequestStatus.APPROVED)),
                        action("workforce.leave.reject", () -> transition(v, LeaveRequestStatus.REJECTED)),
                        action("workforce.leave.cancel", () -> transition(v, LeaveRequestStatus.CANCELLED)));
            }
            return actions;
        }).setHeader(I18n.t("workforce.leave.actions"));
        preferenceGrid.addComponentColumn(v -> action("workforce.common.edit", () -> openPreferenceForm(v))).setHeader("");
        calendarGrid.addComponentColumn(v -> action("workforce.common.edit", () -> openCalendarForm(v))).setHeader("");
    }

    private String employeeLabel(EmployeeMinDto employee) {
        return employee == null ? "" : (StringUtils.hasText(employee.getFirstName()) ? employee.getFirstName() + " " : "")
                + (StringUtils.hasText(employee.getLastName()) ? employee.getLastName() : "#" + employee.getId());
    }

    private void renderTab() {
        content.removeAll();
        switch (selectedTab) {
            case 0 -> { content.add(toolbar("workforce.availability.add.weekly", this::openWeeklyForm), availabilityGrid); load(availability::findAll, availabilityGrid); }
            case 1 -> { content.add(toolbar("workforce.availability.add.block", this::openBlockForm), blockGrid); load(blocks::findAll, blockGrid); }
            case 2 -> { content.add(toolbar("workforce.leave.type.add", this::openLeaveTypeForm), typeGrid); load(leaveTypes::findAll, typeGrid); }
            case 3 -> { content.add(toolbar("workforce.leave.add", () -> openLeaveForm(null)), leaveGrid); load(leaveRequests::findAll, leaveGrid); }
            case 4 -> { content.add(toolbar("workforce.preference.add", this::openPreferenceForm), preferenceGrid); load(preferences::findAll, preferenceGrid); }
            case 5 -> { content.add(toolbar("workforce.calendar.add", this::openCalendarForm), calendarGrid); load(calendar::findAll, calendarGrid); }
            default -> { }
        }
    }

    private HorizontalLayout toolbar(String key, Runnable action) {
        Button create = new Button(I18n.t(key), event -> action.run());
        return new HorizontalLayout(create);
    }

    private <T> void load(PageFetcher<T> fetcher, Grid<T> grid) {
        try {
            ResponseEntity<PaginatedResponseDto<T>> response = fetcher.fetch(0, 500);
            grid.setItems(response == null || response.getBody() == null || response.getBody().getContent() == null
                    ? List.of() : response.getBody().getContent());
        } catch (Exception ex) {
            log.error("Failed to load workforce availability data", ex);
            AppNotifications.error(I18n.t("workforce.availability.load.error"));
        }
    }
    @FunctionalInterface private interface PageFetcher<T> { ResponseEntity<PaginatedResponseDto<T>> fetch(int page, int size); }

    private Button action(String key, Runnable run) { return new Button(I18n.t(key), e -> run.run()); }
    private void transition(LeaveRequestDto request, LeaveRequestStatus status) {
        try {
            leaveRequests.transition(request.getId(), status, null);
            AppNotifications.success(I18n.t("workforce.leave.transition.success"));
            load(leaveRequests::findAll, leaveGrid);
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
                append(I18n.t("workforce.common.saved"));
                return true;
            } catch (Exception ex) {
                log.warn("Unable to save Workforce availability record", ex);
                append(I18n.t("workforce.common.save.error"));
                return false;
            }
        }
    }
}
