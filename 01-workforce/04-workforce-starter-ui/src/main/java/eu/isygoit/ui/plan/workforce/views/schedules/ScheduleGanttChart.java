package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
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
class ScheduleGanttChart extends VerticalLayout {
    private static final String LABEL_WIDTH = "11rem";
    private static final String PREFERENCES_KEY = "workforce.schedule.gantt.preferences";
    private static final String HATCH = "repeating-linear-gradient(45deg, rgba(255,255,255,0.65) 0, "
            + "rgba(255,255,255,0.65) 3px, rgba(0,0,0,0.25) 3px, rgba(0,0,0,0.25) 6px)";
    private static final String HATCH_LEGEND = "repeating-linear-gradient(45deg, rgba(255,255,255,0.9) 0, "
            + "rgba(255,255,255,0.9) 2px, rgba(0,0,0,0.35) 2px, rgba(0,0,0,0.35) 4px)";

    enum ColorBy { SHIFT, TEAM, ORIGIN }

    enum Density {
        COMPACT("1.25rem"), NORMAL("1.75rem"), COMFORTABLE("2.5rem");

        private final String laneHeight;

        Density(String laneHeight) {
            this.laneHeight = laneHeight;
        }
    }

    private record Choice(Long id, String name) {
    }

    private final ScheduleDto schedule;
    private final ZoneId zone;
    private final ComboBox<LocalDate> day = new ComboBox<>(I18n.t("schedule.gantt.day"));
    private final ComboBox<GroupBy> groupBy = new ComboBox<>(I18n.t("schedule.gantt.groupBy"));
    private final ComboBox<ColorBy> colorBy = new ComboBox<>(I18n.t("schedule.gantt.colorBy"));
    private final IntegerField fromHour = new IntegerField(I18n.t("schedule.gantt.fromHour"));
    private final IntegerField toHour = new IntegerField(I18n.t("schedule.gantt.toHour"));
    private final ComboBox<Choice> shiftFilter = new ComboBox<>(I18n.t("schedule.gantt.filter.shift"));
    private final ComboBox<Choice> teamFilter = new ComboBox<>(I18n.t("schedule.gantt.filter.team"));
    private final ComboBox<Density> density = new ComboBox<>(I18n.t("schedule.gantt.density"));
    private final Checkbox showCodes = new Checkbox(I18n.t("schedule.gantt.showCodes"));
    private final Div content = new Div();
    private boolean applyingPreferences;
    private boolean breaksShown;

    /** Loads the user's preferences from the server (empty or failing means "none"). */
    private final java.util.function.Supplier<String> serverLoader;
    /** Persists the user's preferences on the server. */
    private final java.util.function.Consumer<String> serverSaver;

    ScheduleGanttChart(ScheduleDto schedule, java.util.function.Supplier<String> serverLoader,
                       java.util.function.Consumer<String> serverSaver) {
        this.schedule = schedule;
        this.serverLoader = serverLoader;
        this.serverSaver = serverSaver;
        this.zone = zoneOf(schedule.siteTimezone());
        setPadding(false);
        setSpacing(true);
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
        for (var component : List.of(day, groupBy, colorBy, shiftFilter, teamFilter, density)) {
            component.getElement().getStyle().set("min-width", "9rem");
        }
        fromHour.setWidth("7rem");
        toHour.setWidth("7rem");
        day.addValueChangeListener(event -> changed());
        groupBy.addValueChangeListener(event -> changed());
        colorBy.addValueChangeListener(event -> changed());
        density.addValueChangeListener(event -> changed());
        shiftFilter.addValueChangeListener(event -> changed());
        teamFilter.addValueChangeListener(event -> changed());
        fromHour.addValueChangeListener(event -> changed());
        toHour.addValueChangeListener(event -> changed());
        showCodes.addValueChangeListener(event -> changed());
        content.getStyle().set("overflow-x", "auto").set("width", "100%");
        FlexLayout controls = new FlexLayout(day, groupBy, colorBy, fromHour, toHour, shiftFilter, teamFilter,
                density, showCodes);
        controls.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        controls.setAlignItems(FlexComponent.Alignment.END);
        controls.getStyle().set("gap", "var(--lumo-space-s)");
        add(controls, content);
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
        String encoded = new GanttPreferences(groupBy.getValue(), colorBy.getValue(), density.getValue(),
                fromHour.getValue(), toHour.getValue(), showCodes.getValue()).encode();
        getUI().ifPresent(ui -> ui.getPage().executeJs("window.localStorage.setItem($0, $1)",
                PREFERENCES_KEY, encoded));
        try {
            serverSaver.accept(encoded);
        } catch (RuntimeException exception) {
            // The browser copy above remains available; a transient server failure must not break the chart.
        }
    }

    private void apply(GanttPreferences preferences) {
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
        Options options = new Options(groupBy.getValue(),
                fromHour.getValue() == null ? 0 : fromHour.getValue(),
                toHour.getValue() == null ? 24 : toHour.getValue(),
                shiftFilter.getValue() == null ? null : shiftFilter.getValue().id(),
                teamFilter.getValue() == null ? null : teamFilter.getValue().id(),
                showCodes.getValue());
        List<Row> rows = ScheduleGanttModel.build(schedule.assignments(), day.getValue(), zone, options);
        if (rows.isEmpty()) {
            content.add(new Span(I18n.t("schedule.gantt.empty")));
            return;
        }
        Div chart = new Div();
        chart.getStyle().set("min-width", "56rem");
        chart.add(axis(options));
        breaksShown = false;
        Map<String, String> legend = new LinkedHashMap<>();
        for (Row row : rows) {
            chart.add(rowComponent(row, options, legend));
        }
        chart.add(legend(legend));
        content.add(chart);
    }

    private Div axis(Options options) {
        Div track = new Div();
        track.getStyle().set("position", "relative").set("flex", "1").set("height", "1.25rem");
        int span = options.endHour() - options.startHour();
        int step = span <= 8 ? 1 : 2;
        for (int hour = options.startHour(); hour <= options.endHour(); hour += step) {
            double left = (hour - options.startHour()) * 100.0 / span;
            Span tick = new Span(String.format("%02d", hour));
            tick.getStyle().set("position", "absolute").set("left", left + "%")
                    .set("transform", hour == options.startHour() ? "none"
                            : hour == options.endHour() ? "translateX(-100%)" : "translateX(-50%)")
                    .set("font-size", "var(--lumo-font-size-xxs)")
                    .set("color", "var(--lumo-secondary-text-color)");
            track.add(tick);
        }
        return line(new Div(), track);
    }

    private Div rowComponent(Row row, Options options, Map<String, String> legend) {
        String laneHeight = density.getValue().laneHeight;
        int span = options.endHour() - options.startHour();
        Div track = new Div();
        track.getStyle().set("position", "relative").set("flex", "1")
                .set("height", "calc(" + row.lanes().size() + " * " + laneHeight + ")")
                .set("background", "repeating-linear-gradient(to right, var(--lumo-contrast-10pct) 0, "
                        + "var(--lumo-contrast-10pct) 1px, transparent 1px, transparent calc(100% / " + span + "))")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");
        for (int lane = 0; lane < row.lanes().size(); lane++) {
            for (Bar bar : row.lanes().get(lane)) {
                String key = colorKey(bar);
                String color = color(key);
                legend.putIfAbsent(legendLabel(bar), color);
                Span text = new Span(bar.label());
                text.getStyle().set("position", "relative").set("z-index", "1");
                Div block = new Div(text);
                addBreakHatching(block, bar);
                block.getElement().setAttribute("title", bar.tooltip() + (bar.locked()
                        ? " · " + I18n.t("schedule.gantt.locked") : ""));
                block.getStyle().set("position", "absolute")
                        .set("top", "calc(" + lane + " * " + laneHeight + " + 2px)")
                        .set("height", "calc(" + laneHeight + " - 4px)")
                        .set("left", bar.leftPercent() + "%").set("width", bar.widthPercent() + "%")
                        .set("box-sizing", "border-box").set("padding", "0 0.35rem")
                        .set("background", color).set("color", "white").set("border-radius", "4px")
                        .set("font-size", "var(--lumo-font-size-xs)")
                        .set("line-height", "calc(" + laneHeight + " - 6px)")
                        .set("white-space", "nowrap").set("overflow", "hidden").set("text-overflow", "ellipsis")
                        .set("border", bar.locked() ? "2px dashed white" : "1px solid rgba(0,0,0,0.15)");
                track.add(block);
            }
        }
        Span label = new Span(row.label());
        label.getStyle().set("font-weight", "600").set("font-size", "var(--lumo-font-size-s)");
        return line(new Div(label), track);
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
            hatch.getStyle().set("position", "absolute").set("top", "0").set("bottom", "0")
                    .set("left", segment.leftPercent() + "%").set("width", segment.widthPercent() + "%")
                    .set("background", HATCH).set("pointer-events", "none")
                    .set("border-left", "1px dashed rgba(255,255,255,0.85)")
                    .set("border-right", "1px dashed rgba(255,255,255,0.85)").set("box-sizing", "border-box");
            block.add(hatch);
            breaksShown = true;
        }
    }

    private Div legend(Map<String, String> legend) {
        Div box = new Div();
        box.getStyle().set("display", "flex").set("gap", "1rem").set("flex-wrap", "wrap")
                .set("margin-top", "0.75rem").set("padding-left", LABEL_WIDTH);
        if (breaksShown) {
            Span swatch = new Span();
            swatch.getStyle().set("display", "inline-block").set("width", "0.8rem").set("height", "0.8rem")
                    .set("border-radius", "3px").set("margin-right", "0.35rem")
                    .set("border", "1px solid var(--lumo-contrast-30pct)").set("background", HATCH_LEGEND);
            Span item = new Span(swatch, new Span(I18n.t("schedule.gantt.legend.break")));
            item.getStyle().set("font-size", "var(--lumo-font-size-xs)");
            box.add(item);
        }
        legend.forEach((name, color) -> {
            Span swatch = new Span();
            swatch.getStyle().set("display", "inline-block").set("width", "0.8rem").set("height", "0.8rem")
                    .set("border-radius", "3px").set("background", color).set("margin-right", "0.35rem");
            Span item = new Span(swatch, new Span(name));
            item.getStyle().set("font-size", "var(--lumo-font-size-xs)");
            box.add(item);
        });
        return box;
    }

    private Div line(Div labelCell, Div track) {
        labelCell.getStyle().set("width", LABEL_WIDTH).set("flex", "none").set("padding-right", "0.5rem")
                .set("align-self", "center");
        Div line = new Div(labelCell, track);
        line.getStyle().set("display", "flex").set("align-items", "stretch");
        return line;
    }

    private static String color(String key) {
        long hue = Math.floorMod(key.hashCode() * 67L, 360L);
        return "hsl(" + hue + ", 55%, 38%)";
    }
}
