package pro.kayouba.sharevault.service;

public class ResourceForbiddenException extends RuntimeException {

    public ResourceForbiddenException() {
        super("Accès refusé à cette ressource");
    }
}
