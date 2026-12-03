import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { authGuard, guestGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('authGuard', () => {
  const auth = { isAuthenticated: vi.fn<() => boolean>() };

  function runGuard(url: string): boolean | UrlTree {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    return TestBed.runInInjectionContext(
      () => authGuard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot) as boolean | UrlTree,
    );
  }

  it('lets an authenticated user through', () => {
    auth.isAuthenticated.mockReturnValue(true);

    expect(runGuard('/documents')).toBe(true);
  });

  it('redirects to the login page and remembers the requested page', () => {
    auth.isAuthenticated.mockReturnValue(false);

    const result = runGuard('/documents');

    expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe('/login?returnUrl=%2Fdocuments');
  });

  it('sends an already authenticated user away from the login page', () => {
    auth.isAuthenticated.mockReturnValue(true);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });

    const result = TestBed.runInInjectionContext(
      () => guestGuard({} as ActivatedRouteSnapshot, { url: '/login' } as RouterStateSnapshot) as UrlTree,
    );

    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/documents');
  });
});
