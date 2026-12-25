package eu.isygoit.ui.plan.workforce.views.optimizationprofiles;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.OptimizationProfileFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.ui.plan.workforce.views.optimizationprofiles.dialog.OptimizationProfileFormDialog;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/optimization-profiles", layout = WorkforceMainLayout.class)
@PermitAll
public class OptimizationProfileView extends AbstractPaginatedView<OptimizationProfileDto> {

    private final OptimizationProfileFeignService service;

    @Autowired
    public OptimizationProfileView(OptimizationProfileFeignService service) {
        this.service = service;
        try {
            ResponseEntity<List<OptimizationProfileDto>> response = service.presets();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No optimization profile presets were returned.");
            }
        } catch (RuntimeException exception) {
            log.error("Failed to initialize optimization profile presets", exception);
            AppNotifications.error(I18n.t("optimizationProfile.view.load.error"));
        }
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<OptimizationProfileDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends OptimizationProfileDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(OptimizationProfileDto profile) {
        return new OptimizationProfileCard(this, profile);
    }

    @Override
    protected boolean configureGrid(Grid<OptimizationProfileDto> grid) {
        grid.addColumn(OptimizationProfileDto::getCode).setHeader(I18n.t("optimizationProfile.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(OptimizationProfileDto::getName).setHeader(I18n.t("optimizationProfile.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(profile -> Boolean.TRUE.equals(profile.getDefaultProfile())
                        ? I18n.t("optimizationProfile.default") : "")
                .setHeader(I18n.t("optimizationProfile.field.default")).setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(profile -> new HorizontalLayout(
                        action(VaadinIcon.EYE, "common.action.view", () -> openDetailsDialog(profile)),
                        action(VaadinIcon.EDIT, "optimizationProfile.action.edit", () -> openUpdateDialog(profile)),
                        defaultAction(profile),
                        action(VaadinIcon.TRASH, "optimizationProfile.action.delete", () -> confirmDelete(profile))))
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

    private Button defaultAction(OptimizationProfileDto profile) {
        Button button = action(VaadinIcon.STAR, "optimizationProfile.action.setDefault",
                () -> setDefault(profile));
        button.setEnabled(!Boolean.TRUE.equals(profile.getDefaultProfile()));
        return button;
    }

    void setDefault(OptimizationProfileDto profile) {
        OptimizationProfileDto update = copy(profile);
        update.setDefaultProfile(true);
        try {
            ResponseEntity<OptimizationProfileDto> response = service.update(profile.getId(), update);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException(
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response));
            }
            AppNotifications.success(I18n.t("optimizationProfile.default.updated"));
            refresh();
        } catch (Exception exception) {
            log.error("Failed to set default optimization profile {}", profile.getId(), exception);
            AppNotifications.error(I18n.t("optimizationProfile.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    void confirmDelete(OptimizationProfileDto profile) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("optimizationProfile.delete.title"));
        dialog.setText(I18n.t("optimizationProfile.delete.confirm", profile.getName()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("common.action.cancel"));
        dialog.setConfirmText(I18n.t("optimizationProfile.action.delete"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> delete(profile));
        dialog.open();
    }

    private void delete(OptimizationProfileDto profile) {
        try {
            var response = service.delete(profile.getId());
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException(
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response));
            }
            AppNotifications.success(I18n.t("optimizationProfile.delete.success"));
            refresh();
        } catch (Exception exception) {
            log.error("Failed to delete optimization profile {}", profile.getId(), exception);
            AppNotifications.error(I18n.t("optimizationProfile.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    private OptimizationProfileDto copy(OptimizationProfileDto profile) {
        OptimizationProfileDto update = new OptimizationProfileDto();
        update.setId(profile.getId());
        update.setCode(profile.getCode());
        update.setName(profile.getName());
        update.setPresetKey(profile.getPresetKey());
        update.setDefaultProfile(profile.getDefaultProfile());
        update.setDeadlines(profile.getDeadlines());
        update.setTargets(profile.getTargets());
        update.setMachineUse(profile.getMachineUse());
        update.setSkillUse(profile.getSkillUse());
        update.setWorkloadBalance(profile.getWorkloadBalance());
        update.setOvertime(profile.getOvertime());
        update.setSetups(profile.getSetups());
        update.setPreferences(profile.getPreferences());
        update.setCost(profile.getCost());
        return update;
    }

    @Override
    protected boolean matchesSearch(OptimizationProfileDto value, String search) {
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
        new OptimizationProfileFormDialog(this, service, null, this::refresh).open();
    }

    public void openUpdateDialog(OptimizationProfileDto profile) {
        new OptimizationProfileFormDialog(this, service, profile, this::refresh).open();
    }

    public void openDetailsDialog(OptimizationProfileDto profile) {
        WorkforceEntityDetailsDialog.open(profile.getName(), profile,
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.code", VaadinIcon.CODE, profile.getCode()),
                WorkforceEntityDetailsDialog.bool("optimizationProfile.field.default", VaadinIcon.STAR,
                        profile.getDefaultProfile()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.deadlines", VaadinIcon.CALENDAR,
                        profile.getDeadlines()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.targets", VaadinIcon.FLAG,
                        profile.getTargets()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.machineUse", VaadinIcon.COG,
                        profile.getMachineUse()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.skillUse", VaadinIcon.WRENCH,
                        profile.getSkillUse()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.workloadBalance", VaadinIcon.USERS,
                        profile.getWorkloadBalance()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.overtime", VaadinIcon.CLOCK,
                        profile.getOvertime()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.setups", VaadinIcon.COG,
                        profile.getSetups()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.preferences", VaadinIcon.HEART,
                        profile.getPreferences()),
                WorkforceEntityDetailsDialog.field("optimizationProfile.field.cost", VaadinIcon.EURO,
                        profile.getCost()));
    }

    @Override
    protected String getTitleKey() {
        return "optimizationProfile.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "optimizationProfile.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "optimizationProfile.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "optimizationProfile.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "optimizationProfile.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "optimizationProfile.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.SLIDERS;
    }

    @Override
    protected String getLoadErrorKey() {
        return "optimizationProfile.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("optimizationProfile.view.title");
    }
}
