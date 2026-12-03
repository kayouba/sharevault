package pro.kayouba.sharevault.service;

/**
 * L'opération demandée est incompatible avec l'état actuel du lien (révoqué, document supprimé, délai dépassé).
 */
public class LinkStateConflictException extends RuntimeException {

    public LinkStateConflictException(String message) {
        super(message);
    }
}
