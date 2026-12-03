import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { Login, safeReturnUrl } from './login';

describe('Login', () => {
  const auth = { login: vi.fn() };
  let fixture: ComponentFixture<Login>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  async function render(queryParams: Record<string, string> = {}): Promise<void> {
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: auth },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(queryParams) } } },
      ],
    });
    navigateByUrl = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
  }

  function type(selector: string, value: string): void {
    const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit(): Promise<void> {
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  beforeEach(() => auth.login.mockReset());

  it('does not call the API while the form is invalid', async () => {
    await render();
    type('input[type=email]', 'not-an-email');

    await submit();

    expect(auth.login).not.toHaveBeenCalled();
  });

  it('logs in and returns to the requested page', async () => {
    auth.login.mockReturnValue(of(undefined));
    await render({ returnUrl: '/documents/42' });
    type('input[type=email]', 'alice@example.com');
    type('input[type=password]', 'pw');

    await submit();

    expect(auth.login).toHaveBeenCalledWith('alice@example.com', 'pw');
    expect(navigateByUrl).toHaveBeenCalledWith('/documents/42');
  });

  it('shows a clear message on wrong credentials', async () => {
    auth.login.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 401 })));
    await render();
    type('input[type=email]', 'alice@example.com');
    type('input[type=password]', 'wrong');

    await submit();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('incorrect');
  });

  it('only follows internal return URLs', () => {
    expect(safeReturnUrl('/documents')).toBe('/documents');
    expect(safeReturnUrl('//evil.example')).toBe('/documents');
    expect(safeReturnUrl('https://evil.example')).toBe('/documents');
    expect(safeReturnUrl(null)).toBe('/documents');
  });
});
