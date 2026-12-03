import { fileKind } from './file-kind';

describe('fileKind', () => {
  it('reconnaît chaque type accepté par le serveur', () => {
    expect(fileKind('application/pdf')).toEqual({ icon: 'picture_as_pdf', label: 'PDF', tone: 'pdf' });
    expect(fileKind('image/png').label).toBe('Image PNG');
    expect(fileKind('image/jpeg').label).toBe('Image JPEG');
    expect(fileKind('text/plain').tone).toBe('text');
    expect(fileKind('application/vnd.openxmlformats-officedocument.wordprocessingml.document').label).toBe('Word');
  });

  it('retombe sur une icône générique pour un type inconnu', () => {
    expect(fileKind('application/zip')).toEqual({ icon: 'draft', label: 'Fichier', tone: 'text' });
  });
});
