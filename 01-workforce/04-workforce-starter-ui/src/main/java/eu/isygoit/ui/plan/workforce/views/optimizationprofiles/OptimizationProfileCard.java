package eu.isygoit.ui.plan.workforce.views.optimizationprofiles;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.progressbar.ProgressBar;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;

import java.util.Comparator;
import java.util.List;

public final class OptimizationProfileCard
        extends BaseCodeAssignableCard<OptimizationProfileView, Void, OptimizationProfileDto> {

    public OptimizationProfileCard(OptimizationProfileView parentView, OptimizationProfileDto profile) {
        super(parentView, null, profile);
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
        return List.of(
                WorkforceCardActions.icon(VaadinIcon.EYE, "common.action.view",
                        () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT, "optimizationProfile.action.edit",
                        () -> parentView.openUpdateDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.STAR, "optimizationProfile.action.setDefault",
                        () -> parentView.setDefault(item)),
                WorkforceCardActions.icon(VaadinIcon.TRASH, "optimizationProfile.action.delete",
                        () -> parentView.confirmDelete(item)));
    }

    @Override
    protected void buildBodyRows() {
        if (Boolean.TRUE.equals(item.getDefaultProfile())) {
            Span badge = new Span(I18n.t("optimizationProfile.default"));
            badge.addClassName("status-chip");
            badge.addClassName("status-chip--success");
            add(badge);
        }
        List<Weight> dominant = List.of(
                        new Weight("deadlines", item.getDeadlines()),
                        new Weight("targets", item.getTargets()),
                        new Weight("machineUse", item.getMachineUse()),
                        new Weight("skillUse", item.getSkillUse()),
                        new Weight("workloadBalance", item.getWorkloadBalance()),
                        new Weight("overtime", item.getOvertime()),
                        new Weight("setups", item.getSetups()),
                        new Weight("preferences", item.getPreferences()),
                        new Weight("cost", item.getCost()))
                .stream().sorted(Comparator.comparingInt(Weight::value).reversed().thenComparing(Weight::key))
                .limit(3).toList();
        for (Weight weight : dominant) {
            Span label = new Span(I18n.t("optimizationProfile.field." + weight.key()) + " "
                    + weight.value() + "/10");
            ProgressBar bar = new ProgressBar();
            bar.setMin(0);
            bar.setMax(1);
            bar.setValue(weight.value() / 10.0);
            bar.getElement().setAttribute("aria-label", label.getText());
            Div row = new Div(label, bar);
            row.addClassName("optimization-profile-card__weight");
            add(row);
        }
    }

    @Override
    protected String codeOf(OptimizationProfileDto object) {
        return object == null ? null : object.getCode();
    }

    private record Weight(String key, int value) {
    }
}
