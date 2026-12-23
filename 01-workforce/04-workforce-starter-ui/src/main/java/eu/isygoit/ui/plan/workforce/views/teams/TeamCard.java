package eu.isygoit.ui.plan.workforce.views.teams;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;
import eu.isygoit.ui.common.navigation.DeepLink;

import java.util.List;

public final class TeamCard extends BaseCodeAssignableCard<TeamView, Void, TeamDto> {

    private static final String APS_PROJECTS = "aps/projects";

    public TeamCard(TeamView parentView, TeamDto team) {
        super(parentView, null, team);
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String value = item.getName();
        return buildTitleSpan(value == null || value.isBlank() ? "-" : value, value);
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()),
                WorkforceCardContent.detail(item.getManager() == null ? null : item.getManager().getFullName()),
                WorkforceCardContent.detail(I18n.t("team.card.member.count",
                        Integer.toString(item.getMembers() == null ? 0 : item.getMembers().size()))));
        String project = parentView.projectName(item.getHomeProjectId());
        if (project != null) {
            String text = I18n.t("team.card.homeProject", project);
            add(DeepLink.isAvailable(APS_PROJECTS)
                    ? DeepLink.link(text, APS_PROJECTS, project, I18n.t("workforce.link.aps.project"))
                    : WorkforceCardContent.detail(text));
        }
    }

    @Override
    protected String codeOf(TeamDto object) {
        return object == null ? null : object.getCode();
    }
}
