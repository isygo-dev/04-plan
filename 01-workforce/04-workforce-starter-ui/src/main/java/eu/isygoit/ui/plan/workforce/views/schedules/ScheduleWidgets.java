package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;

/**
 * Small presentational building blocks of the schedule screens. They only create components and attach class names;
 * every visual rule (colours, spacing, breakpoints) is in {@code views/_schedule.scss}.
 */
public final class ScheduleWidgets {

    /** Lifecycle shown by the stepper, in order. */
    private static final List<ScheduleStatus> LIFECYCLE = List.of(ScheduleStatus.DRAFT, ScheduleStatus.GENERATING,
            ScheduleStatus.GENERATED, ScheduleStatus.VALIDATED, ScheduleStatus.PUBLISHED);

    /** Tone of a KPI tile or callout; the stylesheet maps each tone to a colour. */
    enum Tone {
        NEUTRAL(""), INFO("info"), GOOD("good"), WARN("warn"), BAD("bad");

        private final String suffix;

        Tone(String suffix) {
            this.suffix = suffix;
        }
    }

    private ScheduleWidgets() {
    }

    /** Coloured pill with the localised status. */
    static Span statusPill(ScheduleStatus status) {
        Span pill = new Span(I18n.t("schedule.status." + status.name().toLowerCase(Locale.ROOT)));
        pill.addClassNames("schedule-status", "schedule-status--" + status.name().toLowerCase(Locale.ROOT));
        return pill;
    }

    /** Draft - generating - generated - validated - published, with the finished steps and the current one marked. */
    static Component stepper(ScheduleStatus current) {
        UnorderedList steps = new UnorderedList();
        steps.addClassName("schedule-stepper");
        steps.getElement().setAttribute("aria-label", I18n.t("schedule.field.status"));
        int currentIndex = LIFECYCLE.indexOf(current);
        for (int index = 0; index < LIFECYCLE.size(); index++) {
            ScheduleStatus status = LIFECYCLE.get(index);
            Span dot = new Span(index < currentIndex ? "✓" : String.valueOf(index + 1));
            dot.addClassName("schedule-stepper__dot");
            Span label = new Span(I18n.t("schedule.status." + status.name().toLowerCase(Locale.ROOT)));
            label.addClassName("schedule-stepper__label");
            ListItem step = new ListItem(dot, label);
            step.addClassName("schedule-stepper__step");
            if (index < currentIndex) {
                step.addClassName("schedule-stepper__step--done");
            } else if (index == currentIndex) {
                step.addClassName("schedule-stepper__step--current");
                step.getElement().setAttribute("aria-current", "step");
            }
            steps.add(step);
        }
        return steps;
    }

    /** A key figure: a big value over a small label, with an accent colour for the tone. */
    static Div kpi(String label, String value, Tone tone) {
        Span valueSpan = new Span(value);
        valueSpan.addClassName("schedule-kpi__value");
        Span labelSpan = new Span(label);
        labelSpan.addClassName("schedule-kpi__label");
        Div tile = new Div(valueSpan, labelSpan);
        tile.addClassName("schedule-kpi");
        if (tone != Tone.NEUTRAL) {
            tile.addClassName("schedule-kpi--" + tone.suffix);
        }
        return tile;
    }

    /** A card grouping one topic, with an optional hint under its title. */
    static Div panel(String title, String hint, Component... body) {
        Div header = new Div();
        header.addClassName("schedule-panel__header");
        if (title != null) {
            H3 heading = new H3(title);
            heading.addClassName("schedule-panel__title");
            header.add(heading);
        }
        Div panel = new Div(header);
        panel.addClassName("schedule-panel");
        if (hint != null) {
            Paragraph hintText = new Paragraph(hint);
            hintText.addClassName("schedule-panel__hint");
            panel.add(hintText);
        }
        panel.add(body);
        return panel;
    }

    /** A short message with an icon; the tone selects its colours. */
    public static Div callout(VaadinIcon icon, String modifier, String text) {
        Div callout = new Div(icon.create(), new Span(text));
        callout.addClassNames("schedule-callout", "schedule-callout--" + modifier);
        callout.getElement().setAttribute("role", modifier.equals("blocking") ? "alert" : "status");
        return callout;
    }

    /** Icon followed by a short text, used in the hero card's metadata line. */
    static Span metaItem(VaadinIcon icon, String text) {
        Span item = new Span(icon.create(), new Span(text));
        item.addClassName("schedule-hero__meta-item");
        return item;
    }

    /**
     * Blinking LED shown while a schedule is being generated. It is a status region with a text alternative, so the
     * blinking is never the only signal; the animation stops for users who prefer reduced motion.
     */
    public static Span generatingLed() {
        Span led = new Span();
        led.addClassName("schedule-led");
        led.getElement().setAttribute("role", "status");
        led.getElement().setAttribute("aria-label", I18n.t("schedule.generating.led"));
        led.getElement().setAttribute("title", I18n.t("schedule.generating.led"));
        return led;
    }

    /** A container carrying only class names. */
    public static Div box(String... classNames) {
        Div div = new Div();
        div.addClassNames(classNames);
        return div;
    }

    /** Tone of a percentage that should reach 100 (full coverage is good, below 90 is bad). */
    static Tone coverageTone(double percent) {
        if (percent >= 99.95) {
            return Tone.GOOD;
        }
        return percent >= 90 ? Tone.WARN : Tone.BAD;
    }
}
