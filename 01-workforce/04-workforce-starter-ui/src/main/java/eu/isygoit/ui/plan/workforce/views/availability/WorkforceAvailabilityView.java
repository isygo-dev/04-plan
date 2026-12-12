package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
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
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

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
    private final AbstractPaginatedView<?>[] panels = new AbstractPaginatedView<?>[6];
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
        return WorkforceAvailabilityCardSupport.employeeLabel(employee);
    }

    private void renderTab() {
        content.removeAll();
        content.add(panelFor(selectedTab));
        content.expand(panels[selectedTab]);
    }

    private AbstractPaginatedView<?> panelFor(int tabIndex) {
        if (panels[tabIndex] == null) {
            panels[tabIndex] = switch (tabIndex) {
                case 0 -> new WeeklyAvailabilityPanel(availability,
                        this::openWeeklyForm, this::openWeeklyForm);
                case 1 -> new AvailabilityBlockPanel(blocks,
                        this::openBlockForm, this::openBlockForm);
                case 2 -> new LeaveTypePanel(leaveTypes,
                        this::openLeaveTypeForm, this::openLeaveTypeForm);
                case 3 -> new LeaveRequestPanel(leaveRequests,
                        () -> openLeaveForm(null), this::openLeaveForm, this::transition);
                case 4 -> new EmployeePreferencePanel(preferences,
                        this::openPreferenceForm, this::openPreferenceForm);
                case 5 -> new WorkforceCalendarPanel(calendar,
                        this::openCalendarForm, this::openCalendarForm);
                default -> throw new IllegalArgumentException("Unknown workforce availability tab: " + tabIndex);
            };
        }
        return panels[tabIndex];
    }

    private void refreshSelectedPanel() {
        if (panels[selectedTab] != null) {
            panels[selectedTab].refresh();
        }
    }

    private void transition(LeaveRequestDto request, LeaveRequestStatus status) {
        try {
            leaveRequests.transition(request.getId(), status, null);
            AppNotifications.success(I18n.t("workforce.leave.transition.success"));
            refreshSelectedPanel();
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

    private ComboBox<Integer> weekdaySelector() {
        ComboBox<Integer> field = new ComboBox<>(I18n.t("workforce.availability.weekday"));
        field.setItems(1, 2, 3, 4, 5, 6, 7);
        field.setItemLabelGenerator(WorkforceAvailabilityCardSupport::weekdayLabel);
        field.setValue(1);
        field.setRequired(true);
        return field;
    }

    private void openWeeklyForm() { openWeeklyForm(null); }
    private void openWeeklyForm(EmployeeAvailabilityDto original) {
        ComboBox<EmployeeMinDto> employee = employeeSelector();
        ComboBox<Integer> day = weekdaySelector();
        TimePicker from = new TimePicker(I18n.t("workforce.availability.from")); TimePicker to = new TimePicker(I18n.t("workforce.availability.to"));
        ComboBox<AvailabilityKind> kind = enumField("workforce.availability.kind", AvailabilityKind.class);
        com.vaadin.flow.component.checkbox.Checkbox mandatory = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.availability.mandatory"));
        if (original != null) {
            selectEmployee(employee, original.getEmployee());
            if (original.getDayOfWeek() != null) day.setValue(original.getDayOfWeek());
            from.setValue(original.getStartTime()); to.setValue(original.getEndTime());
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
        ComboBox<EmployeeMinDto> employee = employeeSelector();
        ComboBox<Integer> day = weekdaySelector();
        TextField shift = new TextField(I18n.t("workforce.preference.shift"));
        IntegerField weight = new IntegerField(I18n.t("workforce.preference.weight")); weight.setMin(1); weight.setMax(100); weight.setValue(10);
        com.vaadin.flow.component.checkbox.Checkbox avoid = new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("workforce.preference.avoid"));
        if (original != null) {
            selectEmployee(employee, original.getEmployee());
            if (original.getDayOfWeek() != null) day.setValue(original.getDayOfWeek());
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
        refreshSelectedPanel();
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
