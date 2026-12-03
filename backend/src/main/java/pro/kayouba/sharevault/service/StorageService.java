package pro.kayouba.sharevault.service;

import java.io.InputStream;

public interface StorageService {

    /**
     * Enregistre le flux sous une clé aléatoire, en calculant taille et empreinte SHA-256 au fil de l'eau.
     *
     * @throws InvalidFileException si le fichier est vide ou dépasse la taille maximale
     */
    StoredFile store(InputStream content);

    InputStream open(String storageKey);
}
