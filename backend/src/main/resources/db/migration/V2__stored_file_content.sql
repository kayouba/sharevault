-- Contenu des fichiers quand le stockage en base est choisi (sharevault.storage.type=database),
-- pour un hébergement sans disque persistant. Vide avec le stockage disque.
CREATE TABLE stored_file_content (
    storage_key VARCHAR(43) PRIMARY KEY,
    content     BYTEA       NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
