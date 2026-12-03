-- Date de la dernière prolongation ou annulation de révocation d'un lien.
ALTER TABLE share_link ADD COLUMN updated_at TIMESTAMPTZ;
