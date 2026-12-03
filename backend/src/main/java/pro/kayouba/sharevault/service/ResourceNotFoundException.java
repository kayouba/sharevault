package pro.kayouba.sharevault.service;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException() {
        super("Ressource introuvable");
    }
}
