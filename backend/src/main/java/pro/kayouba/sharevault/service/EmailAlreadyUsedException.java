package pro.kayouba.sharevault.service;

public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException() {
        super("Adresse email déjà utilisée");
    }
}
