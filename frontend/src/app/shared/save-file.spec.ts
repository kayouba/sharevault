import { filenameFromDisposition } from './save-file';

describe('filenameFromDisposition', () => {
  it('prefers the UTF-8 encoded name', () => {
    const header = `attachment; filename="=?UTF-8?Q?rapport_=C3=A9t=C3=A9.pdf?="; filename*=UTF-8''rapport%20%C3%A9t%C3%A9.pdf`;
    expect(filenameFromDisposition(header)).toBe('rapport été.pdf');
  });

  it('falls back to the plain name, or null', () => {
    expect(filenameFromDisposition('attachment; filename="a.pdf"')).toBe('a.pdf');
    expect(filenameFromDisposition(null)).toBeNull();
  });
});
