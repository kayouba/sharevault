import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { Register } from './register';

describe('Register', () => {
  const auth = { register: vi.fn() };
  let fixture: ComponentFixture<Register>;
  let navigate: ReturnType<typeof vi.spyOn>;

  beforeEach(async () => {
    auth.register.mockReset();
    TestBed.configureTestingModule({
      imports: [Register],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(Register);
    await fixture.whenStable();
  });

  function fill(password: string, confirmation: string): void {
    const values: Record<string, string> = {
      email: 'alice@example.com',
      displayName: 'Alice',
      password,
      confirmation,
    };
    for (const [name, value] of Object.entries(values)) {
      const input = fixture.nativeElement.querySelector(`[formControlName=${name}]`) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
  }

  async function submit(): Promise<void> {
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  it('refuses mismatching passwords', async () => {
    fill('correct-horse-battery', 'correct-horse-batterz');

    await submit();

    expect(auth.register).not.toHaveBeenCalled();
  });

  it('refuses a password shorter than 12 characters', async () => {
    fill('short', 'short');

    await submit();

    expect(auth.register).not.toHaveBeenCalled();
  });

  it('creates the account without sending the confirmation, then goes to login', async () => {
    auth.register.mockReturnValue(of({}));
    fill('correct-horse-battery', 'correct-horse-battery');

    await submit();

    expect(auth.register).toHaveBeenCalledWith({
      email: 'alice@example.com',
      displayName: 'Alice',
      password: 'correct-horse-battery',
    });
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { registered: 1 } });
  });

  it('explains when the email is already used', async () => {
    auth.register.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    fill('correct-horse-battery', 'correct-horse-battery');

    await submit();

    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('déjà utilisée');
  });
});
