import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { Router, provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './services/auth.service';
import { environment } from '../environments/environment';

@Component({ template: '<h1>A page</h1>' })
class PageStub {}

describe('App', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([{ path: '', component: PageStub }]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('shows the header, the page outlet and the footer', async () => {
    const fixture = TestBed.createComponent(App);
    await TestBed.inject(Router).navigateByUrl('/');
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('app-header')).not.toBeNull();
    expect(page.querySelector('main router-outlet')).not.toBeNull();
    expect(page.querySelector('app-footer')).not.toBeNull();
  });

  // Otherwise the footer is drawn at the top while the page's code loads, then jumps down (layout shift)
  it('waits for the first page before showing the footer', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('app-footer')).toBeNull();

    await TestBed.inject(Router).navigateByUrl('/');
    fixture.detectChanges();
    expect(page.querySelector('main h1')?.textContent).toBe('A page');
    expect(page.querySelector('app-footer')).not.toBeNull();
  });

  it("picks up the logged-in user's current role when it starts", () => {
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 1, first_name: 'A', last_name: 'B', email: 'a@test.com', role: 'Author' }));
    localStorage.setItem(AuthService.TOKEN_KEY, 'old.token');

    TestBed.createComponent(App);
    TestBed.inject(HttpTestingController).expectOne(`${environment.apiUrl}/auth/me`)
      .flush({ user: { user_id: 1, first_name: 'A', last_name: 'B', email: 'a@test.com', role: 'Chair' }, token: 'new.token' });

    expect(TestBed.inject(AuthService).getCurrentUser()?.role).toBe('Chair');
  });

  it('asks nothing for a visitor', () => {
    TestBed.createComponent(App);
    TestBed.inject(HttpTestingController).expectNone(`${environment.apiUrl}/auth/me`);
  });
});
