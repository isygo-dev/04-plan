package eu.isygoit.remote.aps;

/**
 * The APS (production planning) service could not be reached or answered with an error. Callers decide what it means:
 * a schedule generation that includes production is blocked, a machine deactivation proceeds with a warning.
 */
public class ApsUnavailableException extends RuntimeException {

    public ApsUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
