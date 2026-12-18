package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.UserDisplayPreference;
import eu.isygoit.repository.UserDisplayPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * Stores UI display preferences per authenticated user. Values are opaque {@code key=value;...} strings
 * limited to a safe character set; the caller's identity always comes from the security context.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserPreferenceService {
    public static final String SCHEDULE_GANTT = "SCHEDULE_GANTT";
    static final int MAX_VALUE_LENGTH = 500;
    private static final Pattern SAFE_VALUE = Pattern.compile("[A-Za-z0-9_=;.\\-]*");

    private final UserDisplayPreferenceRepository preferences;

    @Transactional(readOnly = true)
    public String getGanttPreferences(String tenant, String username) {
        requireUsername(username);
        return preferences.findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey(
                        tenant, username, SCHEDULE_GANTT)
                .map(UserDisplayPreference::getPreferenceValue).orElse("");
    }

    public String saveGanttPreferences(String tenant, String username, String value) {
        requireUsername(username);
        String clean = value == null ? "" : value.trim();
        if (clean.length() > MAX_VALUE_LENGTH || !SAFE_VALUE.matcher(clean).matches()) {
            throw new BadRequestException("The display preferences contain unsupported content.");
        }
        UserDisplayPreference preference = preferences
                .findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey(tenant, username, SCHEDULE_GANTT)
                .orElseGet(() -> UserDisplayPreference.builder().tenant(tenant).username(username)
                        .preferenceKey(SCHEDULE_GANTT).build());
        preference.setPreferenceValue(clean);
        preferences.save(preference);
        return clean;
    }

    private void requireUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new BadRequestException("An authenticated user is required.");
        }
    }
}
