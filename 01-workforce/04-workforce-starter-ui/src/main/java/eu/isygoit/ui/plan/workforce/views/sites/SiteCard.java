package eu.isygoit.ui.plan.workforce.views.sites;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.function.Consumer;

public final class SiteCard extends BaseCodeAssignableCard<SiteView, Void, SiteDto> {

    private final Consumer<SiteDto> onToggleActive;

    public SiteCard(SiteView parentView, SiteDto site, Consumer<SiteDto> onToggleActive) {
        super(parentView, null, site);
        this.onToggleActive = onToggleActive;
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
        boolean active = Boolean.TRUE.equals(item.getActive());
        Button details = WorkforceCardActions.icon(VaadinIcon.EYE,
                "common.action.view", () -> parentView.openDetailsDialog(item));
        Button edit = WorkforceCardActions.icon(VaadinIcon.EDIT,
                "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item));
        Button toggle = WorkforceCardActions.icon(active ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                active ? "workforce.card.action.deactivate.tooltip" : "workforce.card.action.activate.tooltip",
                () -> onToggleActive.accept(item));
        return List.of(details, edit, toggle);
    }

    @Override
    protected void buildBodyRows() {
        Span status = WorkforceCardContent.detail(I18n.t(Boolean.TRUE.equals(item.getActive())
                ? "site.status.active" : "site.status.inactive"));
        status.addClassName("status-chip");
        status.addClassName(Boolean.TRUE.equals(item.getActive())
                ? "status-chip--success" : "status-chip--neutral");
        add(WorkforceCardContent.detail(item.getTimezone()),
                WorkforceCardContent.detail(StringUtils.hasText(item.getAddress()) ? item.getAddress() : null),
                status);
    }

    @Override
    protected String codeOf(SiteDto object) {
        return object == null ? null : object.getCode();
    }
}
