export interface FileKind {
  icon: string;
  label: string;
  tone: 'pdf' | 'image' | 'word' | 'text';
}

const KINDS: Record<string, FileKind> = {
  'application/pdf': { icon: 'picture_as_pdf', label: 'PDF', tone: 'pdf' },
  'image/png': { icon: 'image', label: 'Image PNG', tone: 'image' },
  'image/jpeg': { icon: 'image', label: 'Image JPEG', tone: 'image' },
  'text/plain': { icon: 'article', label: 'Texte', tone: 'text' },
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document': {
    icon: 'description',
    label: 'Word',
    tone: 'word',
  },
};

/** Icône, libellé et couleur d'un fichier, à partir du type retenu par le serveur. */
export function fileKind(contentType: string): FileKind {
  return KINDS[contentType] ?? { icon: 'draft', label: 'Fichier', tone: 'text' };
}
