package eu.isygoit.ui.plan.workforce.views.qualifications;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEntityCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/qualifications", layout = WorkforceMainLayout.class)
@PermitAll
public class QualificationView extends AbstractPaginatedView<QualificationDto> {

    private final QualificationFeignService service;

    @Autowired
    public QualificationView(QualificationFeignService service) {
        this.service = service;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<QualificationDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends QualificationDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(QualificationDto qualification) {
        return new WorkforceEntityCard<>(this, qualification, QualificationDto::getCode, QualificationDto::getName,
                item -> List.of(
                        WorkforceEntityCard.detail(I18n.t(Boolean.TRUE.equals(item.getRegulated())
                                ? "qualification.status.regulated" : "qualification.status.unregulated")),
                        WorkforceEntityCard.detail(item.getValidityDays() == null ? null
                                : I18n.t("qualification.card.validity", item.getValidityDays().toString()))),
                item -> List.of(new Button(I18n.t("qualification.card.edit"), VaadinIcon.EDIT.create(),
                        event -> openUpdateDialog(item))));
    }

    @Override
    protected boolean configureGrid(Grid<QualificationDto> grid) {
        grid.addColumn(QualificationDto::getCode).setHeader(I18n.t("qualification.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(QualificationDto::getName).setHeader(I18n.t("qualification.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getRegulated())
                        ? "qualification.status.regulated" : "qualification.status.unregulated"))
                .setHeader(I18n.t("qualification.field.regulated")).setAutoWidth(true);
        grid.addColumn(value -> value.getValidityDays() == null ? "" : value.getValidityDays().toString())
                .setHeader(I18n.t("qualification.field.validity.days")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("qualification.field.active"),
                QualificationDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<QualificationDto>of(VaadinIcon.EDIT,
                        I18n.t("qualification.card.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(QualificationDto qualification, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(qualification.getCode(), query) || contains(qualification.getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new QualificationFormDialog(this, service, null, this::refresh).open();
    }

    public void openUpdateDialog(QualificationDto qualification) {
        new QualificationFormDialog(this, service, qualification, this::refresh).open();
    }

    @Override
    protected String getTitleKey() {
        return "qualification.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "qualification.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "qualification.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "qualification.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "qualification.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "qualification.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.CLIPBOARD_CHECK;
    }

    @Override
    protected String getLoadErrorKey() {
        return "qualification.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("qualification.view.title");
    }
}
