package eu.isygoit.ui.plan.aps.views.common;

import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.ui.common.filters.FilterBar;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Slf4j
public final class ApsCriteriaSupport {

    private ApsCriteriaSupport() {
    }

    public static Map<String, String> fetchMetadata(
            Supplier<ResponseEntity<List<CriteriaFieldDto>>> metadataRequest) {
        try {
            ResponseEntity<List<CriteriaFieldDto>> response = metadataRequest.get();
            if (response != null && response.getBody() != null) {
                LinkedHashMap<String, String> ordered = new LinkedHashMap<>(response.getBody().size());
                for (CriteriaFieldDto field : response.getBody()) {
                    ordered.put(field.name(), field.type());
                }
                return ordered;
            }
        } catch (Exception e) {
            log.warn("Cannot load aps criteria metadata", e);
        }
        return new LinkedHashMap<>();
    }

    public static FilterBar createFilterBar(Map<String, String> metadata,
                                            Map<String, Class<? extends Enum<?>>> enumHints,
                                            Map<String, String> enumLabelPrefixes,
                                            Consumer<String> onApply, Runnable onClear) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        FilterBar filterBar = new FilterBar(metadata, List.of(), enumHints);
        if (enumLabelPrefixes != null) {
            enumLabelPrefixes.forEach(filterBar::setEnumLabelPrefix);
        }
        filterBar.addClassName("management-filter-bar");
        filterBar.setOnApply(onApply);
        filterBar.setOnClear(onClear);
        return filterBar;
    }
}
