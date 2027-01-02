import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { HeaderComponent } from './header.component';

function render(user: object | null) {
  localStorage.clear();
  if (user) {
    localStorage.setItem('currentUser', JSON.stringify(user));
  }
  TestBed.configureTestingModule({
    imports: [HeaderComponent],
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
  });
  const fixture = TestBed.createComponent(HeaderComponent);
  fixture.detectChanges();
  const links = Array.from(fixture.nativeElement.querySelectorAll('a[href]') as NodeListOf<HTMLAnchorElement>)
    .map(a => a.getAttribute('href'));
  return { fixture, component: fixture.componentInstance, links };
}

describe('HeaderComponent', () => {
  afterEach(() => localStorage.clear());

  it('offers the login link to visitors', () => {
    const { links } = render(null);
    expect(links).toContain('/auth');
    expect(links).not.toContain('/paper-submission');
  });

  it('shows each role its own pages', () => {
    expect(render({ user_id: 8, role: 'Author', first_name: 'John', last_name: 'Author' }).links)
      .toEqual(expect.arrayContaining(['/paper-submission', '/registration-payment']));
    TestBed.resetTestingModule();

    const chair = render({ user_id: 10, role: 'Chair', first_name: 'Cara', last_name: 'Chair' });
    expect(chair.links).toEqual(expect.arrayContaining(['/conference', '/scheduling-program', '/review-setup']));
    expect(chair.links).not.toContain('/admin-dashboard');
    TestBed.resetTestingModule();

    const admin = render({ user_id: 1, role: 'Admin', first_name: 'Ada', last_name: 'Admin' });
    expect(admin.links).toContain('/admin-dashboard');
    expect(admin.fixture.nativeElement.textContent).toContain('Ada Admin');
  });

  // On laptop-width windows only the avatar shows, so it carries the name
  // Registration is for authors with an accepted paper, so the guard sent the Admin away from it
  it("doesn't offer the Admin the registration page", () => {
    const admin = render({ user_id: 1, role: 'Admin', first_name: 'Ada', last_name: 'Admin' });
    expect(admin.links).not.toContain('/registration-payment');
  });

  it("names the signed-in user on the avatar's tooltip", () => {
    const { fixture } = render({ user_id: 1, role: 'Admin', first_name: 'Ada', last_name: 'Admin' });
    const profile = fixture.nativeElement.querySelector('a[href="/user-profile"]') as HTMLAnchorElement;
    expect(profile.title).toBe('Ada Admin (Admin)');
  });

  it('logs out and goes back to the landing page', () => {
    const { component, fixture } = render({ user_id: 8, role: 'Author', first_name: 'John', last_name: 'Author' });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    component.logout();
    fixture.detectChanges();

    expect(localStorage.getItem('currentUser')).toBeNull();
    expect(component.isLoggedIn).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/']);
  });

  // Below 900px the links fold into a menu behind one button
  const author = { user_id: 8, role: 'Author', first_name: 'John', last_name: 'Author' };
  const menuButton = (el: HTMLElement) => el.querySelector('button[aria-controls="main-nav"]') as HTMLButtonElement | null;

  it('opens and closes the menu from its button', () => {
    const { fixture } = render(author);
    const el = fixture.nativeElement as HTMLElement;
    expect(menuButton(el)?.getAttribute('aria-expanded')).toBe('false');

    menuButton(el)!.click();
    fixture.detectChanges();
    expect(menuButton(el)!.getAttribute('aria-expanded')).toBe('true');
    expect(el.querySelector('#main-nav')!.classList).toContain('open');

    menuButton(el)!.click();
    fixture.detectChanges();
    expect(menuButton(el)!.getAttribute('aria-expanded')).toBe('false');
  });

  it('closes the menu after choosing a page', () => {
    const { fixture } = render(author);
    const el = fixture.nativeElement as HTMLElement;
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    menuButton(el)!.click();
    fixture.detectChanges();

    (el.querySelector('#main-nav a') as HTMLAnchorElement).click();
    fixture.detectChanges();

    expect(menuButton(el)!.getAttribute('aria-expanded')).toBe('false');
  });

  it('closes the menu on Escape', () => {
    const { fixture } = render(author);
    const el = fixture.nativeElement as HTMLElement;
    menuButton(el)!.click();
    fixture.detectChanges();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(menuButton(el)!.getAttribute('aria-expanded')).toBe('false');
  });

  it('has no menu button for visitors', () => {
    const { fixture, links } = render(null);
    expect(menuButton(fixture.nativeElement)).toBeNull();
    expect(links).toContain('/auth');
  });

  it('labels the logout button', () => {
    const { fixture } = render(author);
    const logout = fixture.nativeElement.querySelector('.btn-logout') as HTMLButtonElement;
    expect(logout.getAttribute('aria-label')).toBe('Logout');
  });
});
