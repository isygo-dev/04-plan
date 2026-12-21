package eu.isygoit.ui.plan.aps.views.start;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.function.Supplier;

/**
 * Getting-started checklist of the production data: projects, lines, dependencies, then the steps that are not built
 * yet (orders, materials). A step is done when its data exists; the state is read once when the page opens. When a
 * service cannot answer, the step is shown as "unknown" instead of failing the page.
 */
@Slf4j
public final class StartChecklist extends VerticalLayout {

    private enum State { DONE, TODO, SOON, UNKNOWN }

    private record Step(String key, VaadinIcon icon, String route, State state) {
    }

    public StartChecklist(ProjectFeignService projects, ProductionLineFeignService lines,
                          ProductionOrderFeignService orders) {
        setPadding(false);
        setSpacing(true);
        add(new H3(I18n.t("aps.start.checklist.title")));

        State projectsState = state(() -> count(body(projects.getCount())));
        State linesState = state(() -> count(body(lines.getCount())));
        State ordersState = state(() -> count(body(orders.getCount())));
        State dependenciesState = state(() -> {
            var response = lines.findAllList();
            List<ProductionLineDto> all = response == null || response.getBody() == null
                    ? List.of() : response.getBody();
            boolean any = all.stream().anyMatch(line -> line.getDependencies() != null
                    && !line.getDependencies().isEmpty());
            return any ? State.DONE : State.TODO;
        });
        List<Step> steps = List.of(
                new Step("projects", VaadinIcon.ROCKET, "aps/projects", projectsState),
                new Step("lines", VaadinIcon.CLUSTER, "aps/production-lines", linesState),
                new Step("dependencies", VaadinIcon.CONNECT, "aps/production-lines", dependenciesState),
                new Step("orders", VaadinIcon.CLIPBOARD_TEXT, "aps/production-orders", ordersState),
                new Step("materials", VaadinIcon.CUBES, "aps/materials", State.SOON));
        for (int i = 0; i < steps.size(); i++) {
            add(row(i + 1, steps.get(i)));
        }
    }

    private static Long body(org.springframework.http.ResponseEntity<Long> response) {
        return response == null ? null : response.getBody();
    }

    private static State count(Long value) {
        return value != null && value > 0 ? State.DONE : State.TODO;
    }

    private static State state(Supplier<State> reader) {
        try {
            return reader.get();
        } catch (Exception exception) {
            log.warn("Cannot read the state of a getting-started step", exception);
            return State.UNKNOWN;
        }
    }

    private HorizontalLayout row(int number, Step step) {
        Icon status = switch (step.state()) {
            case DONE -> VaadinIcon.CHECK_CIRCLE.create();
            case SOON -> VaadinIcon.CLOCK.create();
            case TODO, UNKNOWN -> VaadinIcon.CIRCLE_THIN.create();
        };
        String statusKey = switch (step.state()) {
            case DONE -> "aps.start.state.done";
            case TODO -> "aps.start.state.todo";
            case SOON -> "aps.start.state.soon";
            case UNKNOWN -> "aps.start.state.unknown";
        };
        status.getElement().setAttribute("title", I18n.t(statusKey));
        status.setColor(step.state() == State.DONE ? "var(--lumo-success-color)" : "var(--lumo-contrast-50pct)");
        Span title = new Span(number + ". " + I18n.t("aps.start.step." + step.key()));
        title.getStyle().set("font-weight", "600");
        Span state = new Span(I18n.t(statusKey));
        state.getStyle().set("color", "var(--lumo-secondary-text-color)");
        Button go = new Button(I18n.t("aps.start.go"), step.icon().create(),
                event -> UI.getCurrent().navigate(step.route()));
        go.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Span help = new Span();
        help.add(ApsFieldHelp.of(title, I18n.t("aps.start.help." + step.key())));
        HorizontalLayout row = new HorizontalLayout(status, help, state, go);
        row.setAlignItems(Alignment.CENTER);
        row.setWidthFull();
        return row;
    }
}
