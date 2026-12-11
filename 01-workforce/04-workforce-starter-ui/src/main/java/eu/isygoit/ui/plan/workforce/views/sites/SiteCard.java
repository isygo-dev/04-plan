package eu.isygoit.ui.plan.workforce.views.sites;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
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
        Button edit = new Button(I18n.t("site.card.edit"), VaadinIcon.EDIT.create(),
                event -> parentView.openUpdateDialog(item));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        boolean active = Boolean.TRUE.equals(item.getActive());
        Button toggle = new Button(I18n.t(active ? "site.card.deactivate" : "site.card.activate"),
                active ? VaadinIcon.POWER_OFF.create() : VaadinIcon.CHECK.create(),
                event -> onToggleActive.accept(item));
        toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        return List.of(edit, toggle);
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
