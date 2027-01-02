import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, NavigationError, Router, RouterOutlet } from '@angular/router';
import { filter, map, take } from 'rxjs';
import { HeaderComponent } from './layout/header/header.component';
import { FooterComponent } from './layout/footer/footer.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, HeaderComponent, FooterComponent],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  title = 'ScholarSync - Conference Management System';

  /**
   * True once the first page is on screen. Until then the footer stays out, or it would be drawn
   * at the top while the page's code loads and then jump down (a layout shift in Lighthouse).
   */
  readonly firstPageShown = toSignal(
    inject(Router).events.pipe(
      filter(event => event instanceof NavigationEnd || event instanceof NavigationError),
      map(() => true),
      take(1)
    ),
    { initialValue: false }
  );
}
