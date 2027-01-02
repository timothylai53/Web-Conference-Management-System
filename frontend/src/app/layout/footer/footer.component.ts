import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';


@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [RouterLink],
  template: `
    <footer class="app-footer">
      <div class="footer-container">

        <div class="footer-col brand-col">
          <div class="footer-logo">
            <img src="/assets/logo.png" alt="ScholarSync" class="footer-logo-img" width="160" height="136">
            ScholarSync
          </div>
          <p class="footer-desc">
            Streamlining academic conference management with precision,
            elegance, and efficiency for organizers and authors worldwide.
          </p>
          <div class="social-links">
            <a [href]="repoUrl" target="_blank" rel="noopener noreferrer" class="social-link"
               aria-label="Source code on GitHub" title="Source code on GitHub">
              <span class="material-icons" aria-hidden="true">code</span>
            </a>
          </div>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Platform</h2>
          <ul class="link-list">
            <li><a routerLink="/conference">Find Conferences</a></li>
            <li><a routerLink="/paper-submission">Submit a Paper</a></li>
            <li><a routerLink="/reviewer-registration">Become a Reviewer</a></li>
            <li><a routerLink="/auth">Sign In</a></li>
          </ul>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Resources</h2>
          <ul class="link-list">
            <li><a [href]="apiDocsUrl" target="_blank" rel="noopener noreferrer">API Documentation</a></li>
            <li><a [href]="docsUrl + 'architecture.md'" target="_blank" rel="noopener noreferrer">Architecture</a></li>
            <li><a [href]="docsUrl + 'accessibility.md'" target="_blank" rel="noopener noreferrer">Accessibility</a></li>
            <li><a [href]="docsUrl + 'test-report.md'" target="_blank" rel="noopener noreferrer">Test Report</a></li>
          </ul>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Project</h2>
          <ul class="link-list">
            <li><a [href]="repoUrl" target="_blank" rel="noopener noreferrer">Source Code</a></li>
            <li><a href="https://youtu.be/k4AKBp7g1rQ" target="_blank" rel="noopener noreferrer">Video Presentation</a></li>
          </ul>
        </div>

      </div>

      <div class="footer-bottom">
        <p>&copy; {{ year }} ScholarSync System. All rights reserved.</p>
        <div class="meta-links">
          <span>System Status: <span class="status-ok">● Operational</span></span>
        </div>
      </div>
    </footer>
  `,
  styleUrl: './footer.component.css'
})
export class FooterComponent {
  readonly repoUrl = 'https://github.com/timothylai53/Web-Conference-Management-System';
  readonly docsUrl = `${this.repoUrl}/blob/main/docs/`;
  /** Swagger UI, served by the backend next to the API */
  readonly apiDocsUrl = environment.apiUrl.replace(/\/api$/, '/swagger-ui/index.html');
  /** Taken from the clock so the copyright line never goes stale */
  readonly year = new Date().getFullYear();
}
