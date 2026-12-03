package pro.kayouba.sharevault.web.exception;

import pro.kayouba.sharevault.domain.AccessOutcome;

/**
 * Levée par le contrôleur public après journalisation du refus, jamais par le service.
 */
public class PublicAccessDeniedException extends RuntimeException {

    private final AccessOutcome outcome;

    public PublicAccessDeniedException(AccessOutcome outcome) {
        super("Accès public refusé");
        this.outcome = outcome;
    }

    public AccessOutcome getOutcome() {
        return outcome;
    }
}
