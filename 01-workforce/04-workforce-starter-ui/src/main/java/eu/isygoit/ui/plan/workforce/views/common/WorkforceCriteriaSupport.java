package eu.isygoit.ui.plan.workforce.views.common;

import eu.isygoit.dto.common.CriteriaFieldDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
public final class WorkforceCriteriaSupport {

    private WorkforceCriteriaSupport() {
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
            log.warn("Cannot load workforce criteria metadata", e);
        }
        return new LinkedHashMap<>();
    }
}
