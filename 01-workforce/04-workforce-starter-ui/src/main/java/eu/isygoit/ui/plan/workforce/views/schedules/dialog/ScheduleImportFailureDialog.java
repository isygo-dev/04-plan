package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.NoActionDialog;
import eu.isygoit.ui.plan.workforce.views.common.ServiceErrors;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Explains why a Plan Core result was not imported and what can be done about it. It stays open until the user
 * acknowledges it. The service names the violated rules in its answer; each one belongs to a family of problems that
 * has its own explanation and solutions.
 */
public final class ScheduleImportFailureDialog extends NoActionDialog {

    private static final Pattern CODE = Pattern.compile("\\b[A-Z]+(?:_[A-Z]+)+\\b");
    private static final Pattern VIOLATION = Pattern.compile("- ([A-Z_]+): (.*)");

    private ScheduleImportFailureDialog(String detail) {
        super(I18n.t("schedule.import.failure.title"));
        // unlike other information dialogs, it is only closed with its button
        setCloseOnEsc(false);
        setCloseOnOutsideClick(false);
        setWidth("min(40rem, 95vw)");

        add(new Paragraph(I18n.t("schedule.import.failure.intro")));
        families(detail).forEach(family -> add(explanation(family)));

        if (detail != null) {
            Div technical = new Div();
            technical.setText(translated(detail));
            technical.getStyle().set("white-space", "pre-wrap").set("font-size", "var(--lumo-font-size-s)");
            add(new Details(I18n.t("schedule.import.failure.details"), technical));
        }
    }

    public static void explain(Throwable failure) {
        new ScheduleImportFailureDialog(ServiceErrors.detail(failure).orElse(null)).open();
    }

    /** The violations listed by the service, each under the translated name of its rule. */
    private static String translated(String detail) {
        return detail.lines().map(line -> {
            Matcher matcher = VIOLATION.matcher(line);
            return matcher.matches() && family(matcher.group(1)) != null
                    ? "• " + I18n.t("schedule.import.failure.code." + matcher.group(1)) + " — " + matcher.group(2)
                    : line;
        }).collect(Collectors.joining("\n"));
    }

    private static Div explanation(String family) {
        String key = "schedule.import.failure." + family;
        UnorderedList solutions = new UnorderedList();
        for (String solution : I18n.t(key + ".solutions").split("\\|")) {
            solutions.add(new ListItem(solution.trim()));
        }
        Span label = new Span(I18n.t("schedule.import.failure.solutions"));
        label.getStyle().set("font-weight", "600");
        Div block = new Div(new H4(I18n.t(key + ".title")), new Paragraph(I18n.t(key + ".cause")), label, solutions);
        block.getStyle().set("border-left", "4px solid var(--lumo-error-color)")
                .set("padding-left", "var(--lumo-space-m)").set("margin-bottom", "var(--lumo-space-m)");
        return block;
    }

    private static Set<String> families(String detail) {
        Set<String> families = new LinkedHashSet<>();
        if (detail != null) {
            Matcher matcher = CODE.matcher(detail);
            while (matcher.find()) {
                String family = family(matcher.group());
                if (family != null) {
                    families.add(family);
                }
            }
            if (families.isEmpty() && detail.contains("Plan Core")) {
                families.add("data");
            }
        }
        if (families.isEmpty()) {
            families.add("generic");
        }
        return families;
    }

    private static String family(String code) {
        return switch (code) {
            case "LINE_DEPENDENCY_VIOLATED" -> "dependency";
            case "MAX_NIGHT_SHIFTS_EXCEEDED", "MINIMUM_REST_VIOLATION", "MIN_WEEKLY_REST_VIOLATION",
                 "MAX_CONSECUTIVE_DAYS_EXCEEDED", "MAX_DAILY_HOURS_EXCEEDED", "MAX_WEEKLY_HOURS_EXCEEDED",
                 "SHIFT_OVERLAP" -> "rules";
            case "CONTRACT_MAX_HOURS_EXCEEDED", "CONTRACT_MIN_HOURS_NOT_MET", "RULE_MAX_CONTRACT_HOURS_EXCEEDED",
                 "RULE_MIN_CONTRACT_HOURS_NOT_MET", "NO_ACTIVE_CONTRACT" -> "contract";
            case "APPROVED_LEAVE_CONFLICT", "MANDATORY_AVAILABILITY_WINDOW_VIOLATION", "MANDATORY_UNAVAILABILITY",
                 "SITE_CLOSED" -> "availability";
            case "REQUIRED_SKILL_MISSING", "MACHINE_QUALIFICATION_MISSING", "EMPLOYEE_FORBIDDEN_MACHINE",
                 "EMPLOYEE_INELIGIBLE", "EMPLOYEE_REFERENCE_MISSING", "TEAM_MEMBERSHIP_INVALID",
                 "TEAM_REFERENCE_INVALID" -> "eligibility";
            case "MACHINE_CAPACITY_EXCEEDED", "MACHINE_COVERAGE_EXCEEDED", "MACHINE_COVERAGE_NOT_MET",
                 "MACHINE_OPERATOR_DUPLICATED", "MACHINE_OVERLAP", "MACHINE_REFERENCE_INVALID",
                 "MACHINE_REQUIREMENT_MISSING", "MACHINE_SHIFT_INVALID", "MACHINE_SHIFT_TIME_INVALID",
                 "MACHINE_TASK_MAPPING_INVALID", "MINIMUM_COVERAGE_NOT_MET", "RUN_UNDERSTAFFED" -> "coverage";
            default -> null;
        };
    }
}
