package eu.isygoit.ui.plan.workforce.views.rules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.rules.dialog.RuleSetFormDialog;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.Locale;
import java.util.Map;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/rule-sets", layout = WorkforceMainLayout.class)
@PermitAll
public class RuleSetView extends AbstractPaginatedView<RuleSetDto> {

    private final RuleSetFeignService service;

    @Autowired
    public RuleSetView(RuleSetFeignService service) {
        this.service = service;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<RuleSetDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends RuleSetDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(RuleSetDto ruleSet) {
        return new RuleSetCard(this, ruleSet, this::toggleActive);
    }

    @Override
    protected boolean configureGrid(Grid<RuleSetDto> grid) {
        grid.addColumn(RuleSetDto::getCode).setHeader(I18n.t("ruleSet.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(RuleSetDto::getName).setHeader(I18n.t("ruleSet.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(RuleSetDto::getVersion).setHeader(I18n.t("ruleSet.field.version"))
                .setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(value -> value.getRules() == null ? 0 : value.getRules().size())
                .setHeader(I18n.t("ruleSet.field.rules")).setAutoWidth(true).setFlexGrow(0);
        WorkforceGridColumns.activeColumn(grid, I18n.t("ruleSet.field.active"), RuleSetDto::getActive);
        grid.addComponentColumn(ruleSet -> new HorizontalLayout(
                action(VaadinIcon.EYE, "common.action.view", () -> openDetailsDialog(ruleSet)),
                action(VaadinIcon.EDIT, "ruleSet.card.edit", () -> openUpdateDialog(ruleSet)),
                toggleAction(ruleSet)))
                .setHeader("").setAutoWidth(true).setFlexGrow(0);
        return true;
    }

    private Button action(VaadinIcon icon, String labelKey, Runnable handler) {
        String label = I18n.t(labelKey);
        Button button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        button.addClassName("wams-action-btn");
        button.setTooltipText(label);
        button.setAriaLabel(label);
        button.addClickListener(event -> handler.run());
        return button;
    }

    private Button toggleAction(RuleSetDto ruleSet) {
        boolean active = Boolean.TRUE.equals(ruleSet.getActive());
        Button button = action(active ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                active ? "ruleSet.card.deactivate" : "ruleSet.card.activate",
                () -> toggleActive(ruleSet));
        button.setEnabled(!Boolean.TRUE.equals(ruleSet.getLocked()));
        return button;
    }

    private void toggleActive(RuleSetDto current) {
        RuleSetDto update = RuleSetDto.builder()
                .id(current.getId()).code(current.getCode()).name(current.getName())
                .version(current.getVersion()).indicative(current.getIndicative())
                .locked(current.getLocked()).active(!Boolean.TRUE.equals(current.getActive()))
                .rules(current.getRules()).build();
        try {
            ResponseEntity<RuleSetDto> response = service.update(current.getId(), update);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException(
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response));
            }
            AppNotifications.success(I18n.t("ruleSet.dialog.active.updated"));
            refresh();
        } catch (Exception ex) {
            log.error("Failed to change active state for rule set {}", current.getId(), ex);
            AppNotifications.error(I18n.t("ruleSet.dialog.active.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    @Override
    protected boolean matchesSearch(RuleSetDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new RuleSetFormDialog(this, service, null, this::refresh).open();
    }

    public void openUpdateDialog(RuleSetDto value) {
        new RuleSetFormDialog(this, service, value, this::refresh).open();
    }

    public void openDetailsDialog(RuleSetDto value) {
        WorkforceEntityDetailsDialog.open(value.getName(), value,
                WorkforceEntityDetailsDialog.field("ruleSet.field.code", VaadinIcon.CODE, value.getCode()),
                WorkforceEntityDetailsDialog.field("ruleSet.field.name", VaadinIcon.BOOK, value.getName()),
                WorkforceEntityDetailsDialog.field("ruleSet.field.version", VaadinIcon.HASH, value.getVersion()),
                WorkforceEntityDetailsDialog.bool("ruleSet.field.indicative", VaadinIcon.INFO_CIRCLE,
                        value.getIndicative()),
                WorkforceEntityDetailsDialog.bool("ruleSet.field.locked", VaadinIcon.LOCK, value.getLocked()),
                WorkforceEntityDetailsDialog.field("ruleSet.rule.section", VaadinIcon.LIST,
                        value.getRules() == null ? null : value.getRules().stream()
                                .map(rule -> I18n.t("ruleSet.rule.type."
                                        + rule.getType().name().toLowerCase(Locale.ROOT)) + ": " + rule.getValue())
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.enumerationLowerCase("schedule.options.breakLoadMode", VaadinIcon.CLOCK,
                        value.getBreakLoadMode(), "schedule.options.breakLoadMode."),
                WorkforceEntityDetailsDialog.enumerationLowerCase("schedule.options.breakCoveragePolicy", VaadinIcon.COG,
                        value.getBreakCoveragePolicy(), "schedule.options.breakCoveragePolicy."),
                WorkforceEntityDetailsDialog.field("schedule.options.breakStaggerWindow", VaadinIcon.CLOCK,
                        value.getBreakStaggerWindowMinutes()),
                WorkforceEntityDetailsDialog.field("schedule.options.breakMinPresent", VaadinIcon.USERS,
                        value.getBreakMinPresentPercent()),
                WorkforceEntityDetailsDialog.active("ruleSet.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    @Override
    protected String getTitleKey() {
        return "ruleSet.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "ruleSet.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "ruleSet.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "ruleSet.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "ruleSet.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "ruleSet.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.CLIPBOARD_CHECK;
    }

    @Override
    protected String getLoadErrorKey() {
        return "ruleSet.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("ruleSet.view.title");
    }
}
