package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

abstract class WorkforceAvailabilityPanel<T> extends AbstractPaginatedView<T> {

    @FunctionalInterface
    interface PageFetcher<T> {
        ResponseEntity<PaginatedResponseDto<T>> fetch(int page, int size);
    }

    @FunctionalInterface
    interface FilteredPageFetcher<T> {
        ResponseEntity<PaginatedResponseDto<T>> fetch(String criteria, int page, int size);
    }

    private final String titleKey;
    private final String createButtonKey;
    private final PageFetcher<T> pageFetcher;
    private final FilteredPageFetcher<T> filteredPageFetcher;
    private final Supplier<ResponseEntity<List<CriteriaFieldDto>>> criteriaMetadataFetcher;
    private final BiPredicate<T, String> searchMatcher;
    private final Runnable createAction;
    private final Map<String, Class<? extends Enum<?>>> fieldEnumHints;
    private final Map<String, String> enumLabelPrefixes;

    WorkforceAvailabilityPanel(String titleKey, String createButtonKey,
            PageFetcher<T> pageFetcher, FilteredPageFetcher<T> filteredPageFetcher,
            Supplier<ResponseEntity<List<CriteriaFieldDto>>> criteriaMetadataFetcher,
            BiPredicate<T, String> searchMatcher, Runnable createAction,
            Map<String, Class<? extends Enum<?>>> fieldEnumHints, Map<String, String> enumLabelPrefixes) {
        this.titleKey = titleKey;
        this.createButtonKey = createButtonKey;
        this.pageFetcher = pageFetcher;
        this.filteredPageFetcher = filteredPageFetcher;
        this.criteriaMetadataFetcher = criteriaMetadataFetcher;
        this.searchMatcher = searchMatcher;
        this.createAction = createAction;
        this.fieldEnumHints = fieldEnumHints;
        this.enumLabelPrefixes = enumLabelPrefixes;
    }

    @Override
    protected PaginatedResponseDto<T> fetchPage(int page, int size) {
        ResponseEntity<PaginatedResponseDto<T>> response = pageFetcher.fetch(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends T> fetchFilteredPage(String criteria, int page, int size) {
        ResponseEntity<PaginatedResponseDto<T>> response = filteredPageFetcher.fetch(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(criteriaMetadataFetcher);
    }

    @Override
    protected Component buildAdditionalToolbar() {
        Map<String, String> criteria = fetchCriteriaMetadata();
        if (criteria == null || criteria.isEmpty()) {
            return null;
        }
        FilterBar filterBar = new FilterBar(criteria, List.of(), fieldEnumHints);
        filterBar.addClassName("management-filter-bar");
        enumLabelPrefixes.forEach(filterBar::setEnumLabelPrefix);
        filterBar.setOnApply(this::applyCriteria);
        filterBar.setOnClear(this::clearCriteria);
        return filterBar;
    }

    @Override
    protected boolean matchesSearch(T item, String search) {
        return searchMatcher.test(item, search);
    }

    @Override
    protected void openCreateDialog() {
        createAction.run();
    }

    @Override
    protected String getTitleKey() {
        return titleKey;
    }

    @Override
    protected String getSubtitleKey() {
        return null;
    }

    @Override
    protected String getCreateButtonKey() {
        return createButtonKey;
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "workforce.availability.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "workforce.common.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "workforce.common.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.INFO_CIRCLE_O;
    }

    @Override
    protected String getLoadErrorKey() {
        return "workforce.availability.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t(titleKey);
    }
}
