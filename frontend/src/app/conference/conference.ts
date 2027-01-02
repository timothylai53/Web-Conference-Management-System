import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterModule } from '@angular/router';
import { ConferenceService } from './conference.service';
import { Conference } from './conference.model';
import { AuthService } from '../services/auth.service';
import { serverMessage } from '../shared/server-message';
import { statusTone } from '../shared/status';

@Component({
  selector: 'app-conference',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './conference.html',
  styleUrl: './conference.css',
  providers: [ConferenceService]
})
export class ConferenceComponent implements OnInit {
  private conferenceService = inject(ConferenceService);
  private cdr = inject(ChangeDetectorRef);
  authService = inject(AuthService);
  readonly tone = statusTone;

  conferences: Conference[] = [];

  // 1. Variable to track which conference to show in the modal
  selectedConference: Conference | null = null;
  /** Why the last delete was refused, e.g. tracks still belong to the conference. */
  errorMessage = '';

  ngOnInit(): void {
    this.loadConferences();
  }

  loadConferences(): void {
    this.conferenceService.getAll().subscribe({
      next: (data) => {
        this.conferences = data;
        this.cdr.detectChanges();
      },
      error: (e) => console.error(e),
    });
  }

  // 2. Open the Modal
  viewDetails(conf: Conference): void {
    this.selectedConference = conf;
  }

  // 3. Close the Modal
  closeDetails(): void {
    this.selectedConference = null;
  }

  deleteConference(id: number): void {
    if (confirm('Are you sure you want to delete this conference?')) {
      this.conferenceService.delete(id).subscribe({
        next: () => {
          this.errorMessage = '';
          this.loadConferences();
        },
        error: (e: HttpErrorResponse) => this.errorMessage = serverMessage(e, 'The conference could not be deleted.')
      });
    }
  }
}
