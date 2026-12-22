package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleGanttModel.Bar;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleGanttModel.GroupBy;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleGanttModel.Options;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleGanttModel.Row;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Daily Gantt diagram of a schedule. The user chooses the day, the grouping (machine, employee or team),
 * what the colours mean (shift, team or origin), the visible hours, shift/team filters, the row
 * density and whether bars show employee names or codes. Settings live for the lifetime of the view.
 */
public class ScheduleGanttChart extends Div {
    static final String PREFERENCES_KEY = "workforce.schedule.gantt.preferences";

    enum ColorBy { SHIFT, TEAM, ORIGIN }

    /** Row density; the lane height of each level is defined by the stylesheet. */
    enum Density { COMPACT, NORMAL, COMFORTABLE }

    private record Choice(Long id, String name) {
    }

    private final ScheduleDto schedule;
    private final ZoneId zone;
    private final ComboBox<LocalDate> day = new ComboBox<>(I18n.t("schedule.gantt.day"));
    private final Button previousDay = new Button(VaadinIcon.ANGLE_LEFT.create());
    private final Button nextDay = new Button(VaadinIcon.ANGLE_RIGHT.create());
    private final ComboBox<GroupBy> groupBy = new ComboBox<>(I18n.t("schedule.gantt.groupBy"));
    private final ComboBox<ColorBy> colorBy = new ComboBox<>(I18n.t("schedule.gantt.colorBy"));
    private final IntegerField fromHour = new IntegerField(I18n.t("schedule.gantt.fromHour"));
    private final IntegerField toHour = new IntegerField(I18n.t("schedule.gantt.toHour"));
    private final ComboBox<Choice> shiftFilter = new ComboBox<>(I18n.t("schedule.gantt.filter.shift"));
    private final ComboBox<Choice> teamFilter = new ComboBox<>(I18n.t("schedule.gantt.filter.team"));
    private final ComboBox<Density> density = new ComboBox<>(I18n.t("schedule.gantt.density"));
    private final Checkbox showCodes = new Checkbox(I18n.t("schedule.gantt.showCodes"));
    private final Div content = new Div();
    private final Div legendBox = new Div();
    private boolean applyingPreferences;
    private boolean breaksShown;
    private GanttPreferences preferences = GanttPreferences.empty();

    /** Loads the user's preferences from the server (empty or failing means "none"). */
    private final java.util.function.Supplier<String> serverLoader;
    /** Persists the user's preferences on the server. */
    private final java.util.function.Consumer<String> serverSaver;

    public ScheduleGanttChart(ScheduleDto schedule, java.util.function.Supplier<String> serverLoader,
                       java.util.function.Consumer<String> serverSaver) {
        this.schedule = schedule;
        this.serverLoader = serverLoader;
        this.serverSaver = serverSaver;
        this.zone = zoneOf(schedule.siteTimezone());
        addClassName("schedule-gantt");
        List<LocalDate> days = new ArrayList<>();
        for (LocalDate value = schedule.startDate(); !value.isAfter(schedule.endDate()); value = value.plusDays(1)) {
            days.add(value);
        }
        day.setItems(days);
        day.setAllowCustomValue(false);
        day.setValue(days.get(0));
        configure(groupBy, GroupBy.values(), value -> I18n.t("schedule.gantt.group."
                + value.name().toLowerCase(Locale.ROOT)));
        groupBy.setValue(schedule.assignments().stream().anyMatch(value -> value.machineId() != null)
                ? GroupBy.MACHINE : GroupBy.EMPLOYEE);
        configure(colorBy, ColorBy.values(), value -> I18n.t("schedule.gantt.color."
                + value.name().toLowerCase(Locale.ROOT)));
        colorBy.setValue(ColorBy.SHIFT);
        configure(density, Density.values(), value -> I18n.t("schedule.gantt.density."
                + value.name().toLowerCase(Locale.ROOT)));
        density.setValue(Density.NORMAL);
        configureHour(fromHour, 0, 23, 0);
        configureHour(toHour, 1, 24, 24);
        configureFilter(shiftFilter, choices(schedule.assignments(), true));
        configureFilter(teamFilter, choices(schedule.assignments(), false));
        showCodes.setValue(false);
        configureDayNavigation(days.get(0), days.get(days.size() - 1));
        day.addValueChangeListener(event -> changed());
        groupBy.addValueChangeListener(event -> changed());
        colorBy.addValueChangeListener(event -> changed());
        density.addValueChangeListener(event -> changed());
        shiftFilter.addValueChangeListener(event -> changed());
        teamFilter.addValueChangeListener(event -> changed());
        fromHour.addValueChangeListener(event -> changed());
        toHour.addValueChangeListener(event -> changed());
        showCodes.addValueChangeListener(event -> changed());
        content.addClassName("schedule-gantt__scroll");
        legendBox.addClassName("schedule-gantt__legend");
        Div dayNav = new Div(previousDay, day, nextDay);
        dayNav.addClassName("schedule-gantt__day-nav");
        Div controls = new Div(dayNav, groupBy, colorBy, fromHour, toHour, shiftFilter, teamFilter, density, showCodes);
        controls.addClassName("schedule-gantt__controls");
        add(controls, content, legendBox);
        render();
    }

    @Override
    protected void onAttach(com.vaadin.flow.component.AttachEvent event) {
        super.onAttach(event);
        String serverValue = loadFromServer();
        if (serverValue != null && !serverValue.isBlank()) {
            apply(GanttPreferences.decode(serverValue));
            return;
        }
        // No server-side preference yet: fall back to the browser copy.
        event.getUI().getPage().executeJs("return window.localStorage.getItem($0)", PREFERENCES_KEY)
                .then(String.class, value -> apply(GanttPreferences.decode(value)));
    }

    private void changed() {
        if (applyingPreferences) {
            return;
        }
        savePreferences();
        render();
    }

    private String loadFromServer() {
        try {
            return serverLoader.get();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private void savePreferences() {
        String serverValue = loadFromServer();
        if (serverValue != null && !serverValue.isBlank()) {
            preferences = GanttPreferences.decode(serverValue);
        }
        preferences = preferences.withChartOptions(groupBy.getValue(), colorBy.getValue(), density.getValue(),
                fromHour.getValue(), toHour.getValue(), showCodes.getValue());
        String encoded = preferences.encode();
        getUI().ifPresent(ui -> ui.getPage().executeJs("window.localStorage.setItem($0, $1)",
                PREFERENCES_KEY, encoded));
        try {
            serverSaver.accept(encoded);
        } catch (RuntimeException exception) {
            // The browser copy above remains available; a transient server failure must not break the chart.
        }
    }

    private void apply(GanttPreferences preferences) {
        this.preferences = preferences == null ? GanttPreferences.empty() : preferences;
        preferences = this.preferences;
        applyingPreferences = true;
        try {
            if (preferences.groupBy() != null && (preferences.groupBy() != GroupBy.MACHINE
                    || schedule.assignments().stream().anyMatch(value -> value.machineId() != null))) {
                groupBy.setValue(preferences.groupBy());
            }
            if (preferences.colorBy() != null) {
                colorBy.setValue(preferences.colorBy());
            }
            if (preferences.density() != null) {
                density.setValue(preferences.density());
            }
            if (preferences.fromHour() != null && preferences.toHour() != null) {
                fromHour.setValue(preferences.fromHour());
                toHour.setValue(preferences.toHour());
            }
            if (preferences.showCodes() != null) {
                showCodes.setValue(preferences.showCodes());
            }
        } finally {
            applyingPreferences = false;
        }
        render();
    }

    /**
     * Left / right arrows around the day selector: they move one day at a time and are disabled on the first and
     * last day of the schedule. Keyboard: the arrows are ordinary buttons, reachable with Tab and Enter.
     */
    private void configureDayNavigation(LocalDate first, LocalDate last) {
        for (Button arrow : List.of(previousDay, nextDay)) {
            arrow.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_CONTRAST);
            arrow.addClassName("schedule-gantt__day-arrow");
        }
        previousDay.setAriaLabel(I18n.t("schedule.gantt.day.previous"));
        previousDay.setTooltipText(I18n.t("schedule.gantt.day.previous"));
        nextDay.setAriaLabel(I18n.t("schedule.gantt.day.next"));
        nextDay.setTooltipText(I18n.t("schedule.gantt.day.next"));
        previousDay.addClickListener(event -> day.setValue(
                ScheduleGanttModel.adjacentDay(day.getValue(), -1, first, last)));
        nextDay.addClickListener(event -> day.setValue(
                ScheduleGanttModel.adjacentDay(day.getValue(), 1, first, last)));
        day.addValueChangeListener(event -> refreshDayArrows(first, last));
        refreshDayArrows(first, last);
    }

    private void refreshDayArrows(LocalDate first, LocalDate last) {
        previousDay.setEnabled(ScheduleGanttModel.hasAdjacentDay(day.getValue(), -1, first, last));
        nextDay.setEnabled(ScheduleGanttModel.hasAdjacentDay(day.getValue(), 1, first, last));
    }

    private static <T> void configure(ComboBox<T> box, T[] items, java.util.function.Function<T, String> label) {
        box.setItems(items);
        box.setItemLabelGenerator(label::apply);
        box.setAllowCustomValue(false);
        box.setClearButtonVisible(false);
    }

    private static void configureHour(IntegerField field, int min, int max, int value) {
        field.setMin(min);
        field.setMax(max);
        field.setStepButtonsVisible(true);
        field.setValue(value);
    }

    private static void configureFilter(ComboBox<Choice> box, List<Choice> choices) {
        box.setItems(choices);
        box.setItemLabelGenerator(value -> Objects.toString(value.name(), String.valueOf(value.id())));
        box.setClearButtonVisible(true);
        box.setPlaceholder(I18n.t("schedule.gantt.filter.all"));
    }

    private static List<Choice> choices(List<ScheduleAssignmentDto> assignments, boolean shifts) {
        Map<Long, String> byId = new TreeMap<>();
        for (ScheduleAssignmentDto value : assignments) {
            Long id = shifts ? value.shiftTemplateId() : value.teamId();
            if (id != null) {
                byId.putIfAbsent(id, shifts ? value.shiftName() : value.teamName());
            }
        }
        return byId.entrySet().stream().map(entry -> new Choice(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(Choice::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private static ZoneId zoneOf(String timezone) {
        try {
            return timezone == null ? ZoneId.systemDefault() : ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            return ZoneId.systemDefault();
        }
    }

    private void render() {
        content.removeAll();
        if (day.getValue() == null || groupBy.getValue() == null || colorBy.getValue() == null
                || density.getValue() == null) {
            return;
        }
        for (Density value : Density.values()) {
            getElement().getClassList().set("schedule-gantt--" + value.name().toLowerCase(Locale.ROOT),
                    value == density.getValue() && value != Density.NORMAL);
        }
        Options options = new Options(groupBy.getValue(),
                fromHour.getValue() == null ? 0 : fromHour.getValue(),
                toHour.getValue() == null ? 24 : toHour.getValue(),
                shiftFilter.getValue() == null ? null : shiftFilter.getValue().id(),
                teamFilter.getValue() == null ? null : teamFilter.getValue().id(),
                showCodes.getValue());
        List<Row> rows = ScheduleGanttModel.build(schedule.assignments(), day.getValue(), zone, options);
        if (rows.isEmpty()) {
            Div empty = new Div(new Span(I18n.t("schedule.gantt.empty")));
            empty.addClassName("schedule-gantt__empty");
            content.add(empty);
            return;
        }
        Div chart = new Div();
        chart.addClassName("schedule-gantt__chart");
        chart.add(axis(options));
        breaksShown = false;
        Map<String, Integer> legend = new LinkedHashMap<>();
        for (Row row : rows) {
            chart.add(rowComponent(row, options, legend));
        }
        content.add(chart);
        legendBox.removeAll();
        fillLegend(legend);
    }

    private Div axis(Options options) {
        Div track = new Div();
        track.addClassNames("schedule-gantt__track", "schedule-gantt__track--axis");
        int span = options.endHour() - options.startHour();
        int step = span <= 8 ? 1 : 2;
        for (int hour = options.startHour(); hour <= options.endHour(); hour += step) {
            Span tick = new Span(String.format("%02d", hour));
            tick.addClassName("schedule-gantt__tick");
            if (hour == options.startHour()) {
                tick.addClassName("schedule-gantt__tick--first");
            } else if (hour == options.endHour()) {
                tick.addClassName("schedule-gantt__tick--last");
            }
            tick.getStyle().set("--left", ((hour - options.startHour()) * 100.0 / span) + "%");
            track.add(tick);
        }
        return line(new Div(), track);
    }

    private Div rowComponent(Row row, Options options, Map<String, Integer> legend) {
        Div track = new Div();
        track.addClassName("schedule-gantt__track");
        // geometry that depends on the data is handed to the stylesheet as custom properties
        track.getStyle().set("--lanes", String.valueOf(row.lanes().size()))
                .set("--hours", String.valueOf(options.endHour() - options.startHour()));
        for (int lane = 0; lane < row.lanes().size(); lane++) {
            for (Bar bar : row.lanes().get(lane)) {
                int hue = hue(colorKey(bar));
                legend.putIfAbsent(legendLabel(bar), hue);
                Span text = new Span(bar.label());
                text.addClassName("schedule-gantt__bar-text");
                Div block = new Div(text);
                block.addClassName("schedule-gantt__bar");
                if (bar.locked()) {
                    block.addClassName("schedule-gantt__bar--locked");
                }
                block.getStyle().set("--lane", String.valueOf(lane)).set("--hue", String.valueOf(hue))
                        .set("--left", bar.leftPercent() + "%").set("--width", bar.widthPercent() + "%");
                block.getElement().setAttribute("title", bar.tooltip() + (bar.locked()
                        ? " · " + I18n.t("schedule.gantt.locked") : ""));
                addBreakHatching(block, bar);
                track.add(block);
            }
        }
        Div label = new Div(new Span(row.label()));
        label.getElement().setAttribute("title", row.label());
        return line(label, track);
    }

    private String colorKey(Bar bar) {
        return switch (colorBy.getValue()) {
            case SHIFT -> "shift:" + Objects.toString(bar.shiftId(), "");
            case TEAM -> "team:" + Objects.toString(bar.teamId(), "");
            case ORIGIN -> "origin:" + Objects.toString(bar.origin(), "SOLVER");
        };
    }

    private String legendLabel(Bar bar) {
        return switch (colorBy.getValue()) {
            case SHIFT -> Objects.toString(bar.shiftName(), "—");
            case TEAM -> Objects.toString(bar.teamName(), "—");
            case ORIGIN -> bar.origin() == null ? "SOLVER" : bar.origin();
        };
    }

    /** Draws the breaks of the assignment as diagonal hatching inside the bar (the person is on break). */
    private void addBreakHatching(Div block, Bar bar) {
        for (ScheduleGanttModel.BreakSegment segment : bar.breaks()) {
            Div hatch = new Div();
            hatch.addClassName("schedule-gantt__hatch");
            hatch.getStyle().set("--left", segment.leftPercent() + "%").set("--width", segment.widthPercent() + "%");
            block.add(hatch);
            breaksShown = true;
        }
    }

    private void fillLegend(Map<String, Integer> legend) {
        if (breaksShown) {
            legendBox.add(legendItem(I18n.t("schedule.gantt.legend.break"), null));
        }
        legend.forEach((name, hue) -> legendBox.add(legendItem(name, hue)));
    }

    private Span legendItem(String name, Integer hue) {
        Span swatch = new Span();
        swatch.addClassName("schedule-gantt__swatch");
        if (hue == null) {
            swatch.addClassName("schedule-gantt__swatch--break");
        } else {
            swatch.getStyle().set("--hue", String.valueOf(hue));
        }
        Span item = new Span(swatch, new Span(name));
        item.addClassName("schedule-gantt__legend-item");
        return item;
    }

    private Div line(Div labelCell, Div track) {
        labelCell.addClassName("schedule-gantt__label");
        Div line = new Div(labelCell, track);
        line.addClassName("schedule-gantt__line");
        return line;
    }

    /** Stable colour of a legend key, as a hue (the stylesheet fixes saturation and lightness). */
    private static int hue(String key) {
        return (int) Math.floorMod(key.hashCode() * 67L, 360L);
    }
}
