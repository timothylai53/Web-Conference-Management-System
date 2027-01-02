import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { FooterComponent } from './footer.component';

describe('FooterComponent', () => {
  let page: HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FooterComponent],
      providers: [provideRouter([])]
    });
    const fixture = TestBed.createComponent(FooterComponent);
    fixture.detectChanges();
    page = fixture.nativeElement as HTMLElement;
  });

  const links = () => Array.from(page.querySelectorAll('a'));
  const link = (text: string) => links().find(a => a.textContent?.trim() === text);

  it('has no link that goes nowhere', () => {
    expect(links().length).toBeGreaterThan(0);
    for (const a of links()) {
      expect(a.getAttribute('href'), a.textContent?.trim()).toMatch(/^(\/[a-z]|https:\/\/|http:\/\/)/);
    }
  });

  it('links the platform column to the app pages', () => {
    expect(link('Find Conferences')?.getAttribute('href')).toBe('/conference');
    expect(link('Submit a Paper')?.getAttribute('href')).toBe('/paper-submission');
    expect(link('Become a Reviewer')?.getAttribute('href')).toBe('/reviewer-registration');
  });

  // Without them the logo is 0 px wide until it loads, and the name beside it moves (layout shift)
  it('gives the logo its pixel size so the brand name does not move', () => {
    const logo = page.querySelector('.footer-logo img')!;
    expect(logo.getAttribute('width')).toBe('160');
    expect(logo.getAttribute('height')).toBe('136');
  });

  it('opens the API docs on the backend and outside links in a new tab safely', () => {
    expect(link('API Documentation')?.getAttribute('href')).toBe('http://localhost:8080/swagger-ui/index.html');
    for (const a of links().filter(l => l.getAttribute('href')?.startsWith('http'))) {
      expect(a.getAttribute('target')).toBe('_blank');
      expect(a.getAttribute('rel')).toContain('noopener');
    }
  });
});
