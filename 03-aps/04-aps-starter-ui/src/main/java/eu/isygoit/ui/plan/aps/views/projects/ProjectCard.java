package eu.isygoit.ui.plan.aps.views.projects;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.aps.views.common.ApsCardActions;
import eu.isygoit.ui.plan.aps.views.common.ApsCardContent;
import eu.isygoit.ui.plan.aps.views.common.ApsEnumTag;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;

import java.time.LocalDate;
import java.util.List;

/**
 * Card of a production project: color dot and name, code, priority, due date (red when overdue), site, status.
 */
public final class ProjectCard extends BaseCard<ProjectView, Void> {

    private final ProjectDto item;

    public ProjectCard(ProjectView parentView, ProjectDto project) {
        super(parentView, null);
        this.item = project;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        return buildTitleSpan(item.getName(), item.getName());
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(ApsCardActions.icon(VaadinIcon.EYE, "common.action.view",
                        () -> parentView.openDetailsDialog(item)),
                ApsCardActions.icon(VaadinIcon.EDIT, "aps.card.action.edit.tooltip",
                        () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        if (item.getColor() != null && !item.getColor().isBlank()) {
            Span dot = new Span();
            dot.getStyle().set("display", "inline-block").set("width", "0.9em").set("height", "0.9em")
                    .set("border-radius", "50%").set("background", item.getColor());
            dot.getElement().setAttribute("title", item.getColor());
            add(dot);
        }
        add(ApsCardContent.detail(item.getCode()));
        add(ApsEnumTag.of(item.getPriority(), "aps.priority"));
        Span due = ApsCardContent.detail(item.getDueDate() == null ? null
                : I18n.t("aps.project.card.due", ApsGridColumns.date(item.getDueDate())));
        if (item.getDueDate() != null && item.getDueDate().isBefore(LocalDate.now())) {
            due.getStyle().set("color", "var(--lumo-error-text-color)");
        }
        add(due);
        add(ApsCardContent.detail(item.getSiteName()));
        add(ApsEnumTag.ofLabel(I18n.t(Boolean.TRUE.equals(item.getActive())
                        ? "grid.status.active" : "grid.status.inactive"),
                Boolean.TRUE.equals(item.getActive()) ? "ACTIVE" : "INACTIVE"));
    }
}
