package pro.kayouba.sharevault.service;

import pro.kayouba.sharevault.domain.AccessOutcome;

/**
 * Résultat d'un accès public. {@code file} n'est renseigné que si l'accès est accordé.
 */
public record AccessResult(AccessOutcome outcome, SharedFile file) {

    static AccessResult granted(SharedFile file) {
        return new AccessResult(AccessOutcome.GRANTED, file);
    }

    static AccessResult refused(AccessOutcome outcome) {
        return new AccessResult(outcome, null);
    }

    public boolean passwordRequired() {
        return outcome == AccessOutcome.BAD_PASSWORD;
    }
}
