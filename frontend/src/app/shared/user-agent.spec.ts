import { describeAgent } from './user-agent';

describe('describeAgent', () => {
  it('résume navigateur et système', () => {
    expect(describeAgent('Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 Chrome/131.0 Safari/537.36'))
      .toBe('Chrome · macOS');
    expect(describeAgent('Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) Version/18.1 Mobile Safari/604.1'))
      .toBe('Safari · iOS');
    expect(describeAgent('Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0 Safari/537.36 Edg/131.0'))
      .toBe('Edge · Windows');
    expect(describeAgent('Mozilla/5.0 (Windows NT 10.0; rv:133.0) Gecko/20100101 Firefox/133.0')).toBe('Firefox · Windows');
  });

  it("garde un libellé neutre quand l'agent est absent ou inconnu", () => {
    expect(describeAgent(null)).toBe('Inconnu');
    expect(describeAgent('curl/8.7.1')).toBe('Autre');
  });
});
