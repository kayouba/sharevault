import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService, SESSION_STORAGE_KEY } from './auth.service';

describe('AuthService', () => {
  let http: HttpTestingController;

  function createService(): AuthService {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthService);
  }

  beforeEach(() => sessionStorage.clear());
  afterEach(() => http.verify());

  it('stores the token after a successful login', () => {
    const service = createService();
    const expiresAt = new Date(Date.now() + 3_600_000).toISOString();

    service.login('alice@example.com', 'pw').subscribe();
    http.expectOne('/api/auth/login').flush({ accessToken: 'jwt', tokenType: 'Bearer', expiresAt });

    expect(service.token()).toBe('jwt');
    expect(service.isLoggedIn()).toBe(true);
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toContain('jwt');
  });

  it('restores a stored session on startup', () => {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify({ token: 'jwt', expiresAt: Date.now() + 60_000 }));

    expect(createService().isAuthenticated()).toBe(true);
  });

  it('forgets an expired token', () => {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify({ token: 'jwt', expiresAt: Date.now() - 1 }));
    const service = createService();

    expect(service.token()).toBeNull();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('ignores a corrupted stored session', () => {
    sessionStorage.setItem(SESSION_STORAGE_KEY, '{not json');

    expect(createService().isAuthenticated()).toBe(false);
  });

  it('removes the token and goes to the login page on logout', () => {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify({ token: 'jwt', expiresAt: Date.now() + 60_000 }));
    const service = createService();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    service.logout();

    expect(service.token()).toBeNull();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
