package eu.isygoit.ui.plan.workforce.views.common;

import java.util.Optional;

/**
 * Reads the explanation a workforce service gives when it refuses a request.
 *
 * <p>Coded refusals (status workflow, timetable Plan) are answered with the status code and, as body, the message
 * already translated by the service into the caller's language. Feign puts a truncated copy of that body in the
 * exception text, so the full body is read from the Feign exception itself, searching the whole cause chain (an
 * asynchronous wrapper repeats the truncated text as its own message). Stateless and thread-safe.
 */
public final class ServiceErrors {

    private ServiceErrors() {
    }

    /**
     * The plain-text body of the first Feign error found in the cause chain; empty when there is none, when the
     * body is empty, or when it is not a plain message (JSON or HTML error pages are not shown to users).
     */
    public static Optional<String> detail(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (cause instanceof feign.FeignException feignException) {
                String body = feignException.contentUTF8();
                if (body != null) {
                    String text = body.trim();
                    if (!text.isEmpty() && !text.startsWith("{") && !text.startsWith("<")) {
                        return Optional.of(text);
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Localized detail for a missing or unsuccessful HTTP response, preserving the status code when available.
     */
    public static String responseMessage(org.springframework.http.ResponseEntity<?> response) {
        return response == null
                ? eu.isygoit.i18n.I18n.t("workforce.error.noResponseReceived")
                : eu.isygoit.i18n.I18n.t("workforce.error.httpStatus", response.getStatusCode());
    }

    /**
     * Best user-visible detail for an error message. Prefer the complete plain-text service response over Feign's
     * truncated exception message, preserve recognized local messages, and use a localized fallback otherwise.
     */
    public static String message(Throwable failure) {
        Optional<String> serviceDetail = detail(failure);
        if (serviceDetail.isPresent()) {
            return serviceDetail.get();
        }
        String message = failure == null || failure.getMessage() == null ? "" : failure.getMessage();
        if (message.startsWith("No ") && message.endsWith(" response")) {
            String subject = message.substring(3, message.length() - " response".length());
            String subjectKey = switch (subject) {
                case "site", "sites" -> "sites";
                case "employee", "employees" -> "employees";
                case "rule sets" -> "ruleSets";
                case "positions" -> "positions";
                case "shift templates" -> "shiftTemplates";
                case "skills" -> "skills";
                case "machines", "machine" -> "machines";
                case "qualifications" -> "qualifications";
                case "project" -> "projects";
                case "APS production model" -> "productionModel";
                default -> null;
            };
            if (subjectKey != null) {
                return eu.isygoit.i18n.I18n.t("workforce.error.noResponse",
                        eu.isygoit.i18n.I18n.t("workforce.error.reference." + subjectKey));
            }
        }
        if ("No response from contract service".equals(message)) {
            return eu.isygoit.i18n.I18n.t("workforce.error.noResponse",
                    eu.isygoit.i18n.I18n.t("contract.view.title"));
        }
        if ("Plan Core returned no scenario job.".equals(message)) {
            return eu.isygoit.i18n.I18n.t("production.event.scenarios.noJob");
        }
        return eu.isygoit.i18n.I18n.t("workforce.error.generic");
    }
}
