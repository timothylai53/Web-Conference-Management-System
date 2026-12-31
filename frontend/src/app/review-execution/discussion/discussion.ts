import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { DiscussionMessage, DiscussionService } from './discussion.service';
import { AuthService } from '../../services/auth.service';

@Component({
  standalone: true,
  selector: 'app-discussion',
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './discussion.html',
  styleUrls: ['./discussion.css']
})
export class DiscussionComponent implements OnInit {

  private route = inject(ActivatedRoute);
  private discussionService = inject(DiscussionService);
  private authService = inject(AuthService);
  private destroyRef = inject(DestroyRef);

  paperId = 0;
  messages: DiscussionMessage[] = [];
  newMessage = '';
  errorMessage = '';
  sending = false;
  currentUserId: number | null = null;

  ngOnInit(): void {
    this.currentUserId = this.authService.getCurrentUser()?.user_id ?? null;
    // Angular reuses this component when only :paperId changes, so follow the parameter
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(params => {
      this.paperId = Number(params.get('paperId'));
      this.messages = [];
      this.errorMessage = '';
      this.loadMessages();
    });
  }

  loadMessages(): void {
    this.discussionService.getMessages(this.paperId).subscribe({
      next: res => {
        this.messages = res;
        this.errorMessage = '';
      },
      error: (err: HttpErrorResponse) => this.showError(err)
    });
  }

  send(): void {
    const text = this.newMessage.trim();
    if (!text || this.sending) return;

    this.sending = true;
    this.discussionService.sendMessage(this.paperId, text).subscribe({
      next: () => {
        this.newMessage = '';
        this.sending = false;
        this.loadMessages();
      },
      error: (err: HttpErrorResponse) => {
        this.sending = false;
        this.showError(err);
      }
    });
  }

  isMine(m: DiscussionMessage): boolean {
    return m.participant_id === this.currentUserId;
  }

  private showError(err: HttpErrorResponse): void {
    this.errorMessage = err.status === 403
      ? 'Only the Chair and the reviewers assigned to this paper can see its discussion.'
      : 'Could not reach the discussion. Please try again.';
  }
}
