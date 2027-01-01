import { Component } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';

@Component({
  selector: 'app-admin-form',
  standalone: true,
  imports: [FormsModule, RouterModule],
  templateUrl: './admin-form.html',
  styleUrls: ['./admin-dashboard.css']
})
export class AdminFormComponent {
  userName = '';
  email = '';

  submitForm() {
    // Logic to handle form submission, like API calls
  }

  resetForm() {
    this.userName = '';
    this.email = '';
  }
}
