package eu.isygoit.ui.plan.workforce.views.schedules;

import eu.isygoit.dto.data.ScheduleFindingDto;
import eu.isygoit.i18n.I18n;

import java.util.Arrays;

/** Proposed correction of a schedule finding, in the language of the user. */
final class FindingCorrections {

    private static final String DIAGNOSTIC = "@schedule.production.diagnostic.";

    private FindingCorrections() {
    }

    static String of(ScheduleFindingDto finding) {
        String message = finding.message();
        if (message != null && message.startsWith(DIAGNOSTIC)) {
            // Same arguments as the message, so the proposal can quote the quantities.
            String[] parts = message.substring(1).split("\\|", -1);
            String key = parts[0].replaceFirst("\\.message$", ".correction");
            String text = I18n.t(key, (Object[]) Arrays.copyOfRange(parts, 1, parts.length));
            if (!missing(text, key)) {
                return text;
            }
        }
        String key = "schedule.finding.correction." + finding.code();
        String text = I18n.t(key);
        return missing(text, key) ? I18n.t("schedule.finding.correction.default") : text;
    }

    private static boolean missing(String text, String key) {
        return text == null || text.startsWith(key) || text.startsWith("!" + key);
    }
}
