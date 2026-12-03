import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { jwtInterceptor } from './jwt.interceptor';

describe('jwtInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  const auth = { token: vi.fn<() => string | null>(), logout: vi.fn() };

  beforeEach(() => {
    auth.token.mockReset().mockReturnValue('jwt');
    auth.logout.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('adds the bearer token to authenticated API calls', () => {
    http.get('/api/documents').subscribe();

    expect(backend.expectOne('/api/documents').request.headers.get('Authorization')).toBe('Bearer jwt');
  });

  it('never sends the token to public or login endpoints', () => {
    http.post('/api/public/abc/download', null).subscribe();
    http.post('/api/auth/login', {}).subscribe();

    expect(backend.expectOne('/api/public/abc/download').request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
  });

  it('never sends the token outside the API', () => {
    http.get('https://example.com/api/documents').subscribe();

    expect(backend.expectOne('https://example.com/api/documents').request.headers.has('Authorization')).toBe(false);
  });

  it('logs out when an authenticated call answers 401', () => {
    http.get('/api/documents').subscribe({ error: () => undefined });
    backend.expectOne('/api/documents').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.logout).toHaveBeenCalled();
  });

  it('does not log out on a wrong link password', () => {
    http.post('/api/public/abc/download', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/public/abc/download').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.logout).not.toHaveBeenCalled();
  });
});
