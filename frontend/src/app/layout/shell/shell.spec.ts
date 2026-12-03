import { initials } from './shell';

describe('initials', () => {
  it('garde la première lettre des deux premiers mots, en majuscules', () => {
    expect(initials('Camille Laurent')).toBe('CL');
    expect(initials('inès  diallo de la Tour')).toBe('ID');
    expect(initials('Lucas')).toBe('L');
    expect(initials('')).toBe('');
  });
});
