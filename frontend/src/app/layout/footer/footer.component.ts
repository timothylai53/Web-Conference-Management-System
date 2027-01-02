import { Component } from '@angular/core';


@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [],
  template: `
    <footer class="app-footer">
      <div class="footer-container">

        <div class="footer-col brand-col">
          <div class="footer-logo">
            <img src="/assets/logo.png" alt="ScholarSync" class="footer-logo-img">
            ScholarSync
          </div>
          <p class="footer-desc">
            Streamlining academic conference management with precision,
            elegance, and efficiency for organizers and authors worldwide.
          </p>
          <div class="social-links">
            <a href="#" class="social-link" aria-label="Twitter">𝕏</a>
            <a href="#" class="social-link" aria-label="LinkedIn">in</a>
            <a href="#" class="social-link" aria-label="GitHub">git</a>
          </div>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Platform</h2>
          <ul class="link-list">
            <li><a href="#">Find Conferences</a></li>
            <li><a href="#">Submit Abstract</a></li>
            <li><a href="#">Peer Review Process</a></li>
            <li><a href="#">Pricing & Plans</a></li>
          </ul>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Resources</h2>
          <ul class="link-list">
            <li><a href="#">Help Center</a></li>
            <li><a href="#">API Documentation</a></li>
            <li><a href="#">Community Guidelines</a></li>
            <li><a href="#">Chair Handbook</a></li>
          </ul>
        </div>

        <div class="footer-col">
          <h2 class="col-title">Legal</h2>
          <ul class="link-list">
            <li><a href="#">Privacy Policy</a></li>
            <li><a href="#">Terms of Service</a></li>
            <li><a href="#">Cookie Policy</a></li>
            <li><a href="#">Contact Support</a></li>
          </ul>
        </div>

      </div>

      <div class="footer-bottom">
        <p>&copy; 2025 ScholarSync System. All rights reserved.</p>
        <div class="meta-links">
          <span>System Status: <span class="status-ok">● Operational</span></span>
        </div>
      </div>
    </footer>
  `,
  styleUrl: './footer.component.css'
})
export class FooterComponent {}
