import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule, Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { filter, firstValueFrom, forkJoin, of } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router } from '@angular/router';
import { PaperSubmissionService, Paper as PaperAPI, Track, Keyword, Author } from './paper-submission.service';
import { FileDownloadService } from '../services/file-download.service';
import { Conference } from '../conference/conference.model';
import { serverMessage } from '../shared/server-message';
import { PaperStatus, isStatus, statusLabel, statusTone } from '../shared/status';

// Angular Material imports
import { MatTableModule } from '@angular/material/table';
import { MatStepperModule } from '@angular/material/stepper';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';

interface AuthorRow {
  first_name: string;
  last_name: string;
  email: string;
  affiliation: string;
  is_corresponding_author: boolean;
  author_order: number;
}

interface PaperDisplay {
  paper_id?: number;
  title: string;
  track_id: number;
  conference_id?: number;
  abstractText: string;
  submission_file?: string;
  file_type?: string;
  version?: number;
  status: string;
  submitted_at?: Date;
  last_updated?: Date;
  submitted_by?: number;
}

@Component({
  selector: 'app-paper-submission',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatTableModule,
    MatStepperModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTooltipModule
  ],
  providers: [PaperSubmissionService],
  templateUrl: './paper-submission.html',
  styleUrl: './paper-submission-material.css',
})
export class PaperSubmission implements OnInit {
  private paperService = inject(PaperSubmissionService);
  private cdr = inject(ChangeDetectorRef);
  private files = inject(FileDownloadService);
  private location = inject(Location);

  constructor() {
    // A redirect back to this page (e.g. from acceptedPaperGuard) reuses it rather than re-creating it
    inject(Router).events.pipe(filter(e => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => this.showMessageSentHere());
  }

  // View control
  currentView: 'dashboard' | 'wizard' | 'detail' = 'dashboard';
  currentStep = 0;
  isAmendment = false; // Track if we're amending a rejected paper
  /** The co-author rows the amended paper had; the edited list replaces them. */
  private originalAuthorIds: number[] = [];
  amendingPaperId?: number; // Store the ID of paper being amended

  // Table columns for Material table
  displayedColumns: string[] = ['paper_id', 'title', 'conference', 'track', 'status', 'submitted_at', 'last_updated', 'actions'];

  // Step 1 - Paper Info
  paperInfo = {
    title: '',
    abstractText: '',
    track_id: 0,
    conference_id: 0
  };

  // Step 2 - Authors
  authors: AuthorRow[] = [{
    first_name: '',
    last_name: '',
    email: '',
    affiliation: '',
    is_corresponding_author: false,
    author_order: 1
  }];

  // Step 3 - File Upload
  fileInfo = {
    submission_file: null as File | null,
    file_type: 'PDF',
    version: 1
  };
  uploadedFileName = '';

  // Step 4 - Keywords
  selectedKeywords: string[] = [];
  newKeyword = '';
  availableKeywords: string[] = [
    'Machine Learning', 'Artificial Intelligence', 'Deep Learning',
    'Natural Language Processing', 'Computer Vision', 'Data Science',
    'Neural Networks', 'Reinforcement Learning', 'Transfer Learning',
    'Edge Computing', 'IoT', 'Big Data', 'Cloud Computing'
  ];

  // Data
  conferences: Conference[] = [];
  tracks: Track[] = [];
  submittedPapers: PaperDisplay[] = [];
  selectedPaper: PaperDisplay | null = null;

  loading = false;
  errorMessage = '';
  /** What the last action did, shown above the page like errorMessage. */
  successMessage = '';

  downloadSubmission(filename: string): void {
    this.files.save(filename).subscribe({
      error: () => {
        this.errorMessage = 'Could not download the file.';
        this.cdr.detectChanges();
      }
    });
  }

  ngOnInit() {
    this.loadConferences();
    this.loadTracks();
    this.loadPapers();
    this.showMessageSentHere();
  }

  /** e.g. why registration isn't open yet (set by acceptedPaperGuard) */
  private showMessageSentHere() {
    const sentHere = (this.location.getState() as { message?: string } | null)?.message;
    if (sentHere) {
      this.errorMessage = sentHere;
      this.cdr.detectChanges();
    }
  }

  loadConferences() {
    this.paperService.getConferences().subscribe({
      next: (conferences) => {
        this.conferences = conferences;
      },
      error: (error) => {
        console.error('Error loading conferences:', error);
        this.errorMessage = 'Failed to load conferences.';
      }
    });
  }

  loadTracks() {
    this.paperService.getAllTracks().subscribe({
      next: (tracks) => {
        this.tracks = tracks;
      },
      error: (error) => {
        console.error('Error loading tracks:', error);
        // Made-up tracks would only fail when the paper is sent
        this.errorMessage = 'Could not load the tracks; please reload the page.';
        this.tracks = [];
      }
    });
  }

  loadPapers() {
    this.loading = true;
    this.errorMessage = '';

    // Get current user from localStorage
    const currentUser = localStorage.getItem('currentUser');
    if (!currentUser) {
      console.warn('No user logged in');
      this.loading = false;
      this.submittedPapers = [];
      return;
    }

    const user = JSON.parse(currentUser);
    const userId = user.user_id;

    // Load only papers submitted by the current user
    this.paperService.getPapersByUserId(userId).subscribe({
      next: (papers) => {
        this.submittedPapers = papers.map(paper => {
          const mapped = {
            paper_id: paper.paper_id,
            title: paper.title,
            track_id: paper.track_id,
            conference_id: paper.conference_id,
            abstractText: paper.abstractText,
            submission_file: paper.submission_file,
            file_type: paper.file_type,
            version: paper.version,
            status: paper.status || PaperStatus.SUBMITTED,
            submitted_at: paper.submitted_at,
            last_updated: paper.last_updated,
            submitted_by: paper.submitted_by
          };
          return mapped;
        });
        this.loading = false;
        // Force change detection
        this.cdr.detectChanges();
      },
      error: (error) => {
        console.error('Error loading papers:', error);
        this.errorMessage = 'Cannot connect to backend server.';
        this.submittedPapers = [];
        this.loading = false;
      }
    });
  }

  // View Navigation
  showDashboard() {
    this.currentView = 'dashboard';
    this.loadPapers();
  }

  showWizard() {
    this.currentView = 'wizard';
    this.currentStep = 0;
    this.isAmendment = false;
    this.amendingPaperId = undefined;
    this.resetForm();
  }

  showAmendWizard(paper: PaperDisplay) {
    this.currentView = 'wizard';
    this.currentStep = 0;
    this.isAmendment = true;
    this.amendingPaperId = paper.paper_id;
    // Only this paper's rows, even if its authors fail to load
    this.originalAuthorIds = [];

    // Pre-populate form with existing paper data
    this.paperInfo = {
      title: paper.title,
      abstractText: paper.abstractText,
      track_id: paper.track_id,
      conference_id: paper.conference_id || 0
    };

    this.fileInfo.version = (paper.version || 1) + 1;

    // Load existing authors for this paper
    this.loadPaperAuthors(paper.paper_id!);
  }

  loadPaperAuthors(paperId: number) {
    this.paperService.getAuthorsByPaperId(paperId).subscribe({
      next: (authors) => {
        this.originalAuthorIds = (authors ?? []).map(a => a.author_id).filter((id): id is number => id != null);
        if (authors && authors.length > 0) {
          this.authors = authors.map(a => ({
            first_name: a.first_name,
            last_name: a.last_name,
            email: a.email,
            affiliation: a.affiliation || '',
            is_corresponding_author: a.is_corresponding_author || false,
            author_order: a.author_order || 1
          }));
        }
      },
      error: (err) => console.error('Error loading authors:', err)
    });
  }

  showDetail(paper: PaperDisplay) {
    this.selectedPaper = paper;
    this.currentView = 'detail';
  }

  /** What the wizard is still missing before the paper can be sent, or '' when it's complete. */
  missingInfo(): string {
    if (!Number(this.paperInfo.conference_id)) return 'Please select a conference';
    if (!this.paperInfo.title.trim()) return 'Please enter paper title';
    if (!this.paperInfo.abstractText.trim()) return 'Please enter abstract';
    if (!Number(this.paperInfo.track_id)) return 'Please select a track';
    if (this.authors.length === 0) return 'Please add at least one author';
    if (this.authors.some(a => !a.first_name.trim() || !a.email.trim())) {
      return 'Please fill in author first name and email';
    }
    // An amendment keeps its current file unless a new one is chosen
    if (!this.fileInfo.submission_file && !this.isAmendment) return 'Please upload a submission file';
    return '';
  }

  // Author Management
  addAuthor() {
    this.authors.push({
      first_name: '',
      last_name: '',
      email: '',
      affiliation: '',
      is_corresponding_author: false,
      author_order: this.authors.length + 1
    });
  }

  removeAuthor(index: number) {
    if (this.authors.length > 1) {
      this.authors.splice(index, 1);
      // Update author orders
      this.authors.forEach((author, i) => author.author_order = i + 1);
    }
  }

  // File Upload
  onFileSelected(event: Event) {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (file) {
      // Validate file size (10MB max)
      if (file.size > 10 * 1024 * 1024) {
        this.errorMessage = 'File size exceeds 10MB limit';
        return;
      }
      // The server only accepts real PDFs
      if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
        this.errorMessage = 'Please upload your paper as a PDF';
        return;
      }

      this.fileInfo.submission_file = file;
      this.uploadedFileName = file.name;
      this.fileInfo.file_type = 'PDF';
      this.errorMessage = '';
    }
  }

  // Upload file to server
  async uploadFile(): Promise<string> {
    if (!this.fileInfo.submission_file) {
      throw new Error('No file selected');
    }

    const formData = new FormData();
    formData.append('file', this.fileInfo.submission_file);

    // A refusal comes back as the HttpErrorResponse, so its reason can be shown
    const response = await firstValueFrom(this.paperService.uploadFile(formData));
    return response.filename; // Return the server-generated filename
  }

  // Keywords Management
  addKeyword() {
    if (this.newKeyword.trim() && !this.selectedKeywords.includes(this.newKeyword.trim())) {
      this.selectedKeywords.push(this.newKeyword.trim());
      this.newKeyword = '';
    }
  }

  toggleKeyword(keyword: string) {
    const index = this.selectedKeywords.indexOf(keyword);
    if (index > -1) {
      this.selectedKeywords.splice(index, 1);
    } else {
      this.selectedKeywords.push(keyword);
    }
  }

  removeKeyword(keyword: string) {
    const index = this.selectedKeywords.indexOf(keyword);
    if (index > -1) {
      this.selectedKeywords.splice(index, 1);
    }
  }

  // Submit Paper (Final Step)
  async submitPaper() {
    // The stepper's Next buttons don't check anything, so check it all here
    const missing = this.missingInfo();
    if (missing) {
      this.errorMessage = missing;
      window.scrollTo({ top: 0, behavior: 'smooth' });
      return;
    }

    this.loading = true;
    this.errorMessage = '';
    this.successMessage = '';

    // Get current user ID
    const currentUser = localStorage.getItem('currentUser');
    if (!currentUser) {
      this.errorMessage = 'You must be logged in to submit a paper';
      this.loading = false;
      return;
    }
    const user = JSON.parse(currentUser);
    const userId = user.user_id;

    try {
      // If this is an amendment, use the amendment endpoint
      if (this.isAmendment && this.amendingPaperId) {
        await this.submitAmendment();
        return;
      }

      // Step 1: Upload file to server
      let uploadedFilename = '';
      if (this.fileInfo.submission_file) {
        uploadedFilename = await this.uploadFile();
      }

      // Step 2: Create Paper with uploaded filename
      const newPaper: PaperAPI = {
        track_id: this.paperInfo.track_id,
        conference_id: this.paperInfo.conference_id,
        title: this.paperInfo.title,
        abstractText: this.paperInfo.abstractText,
        submission_file: uploadedFilename, // Use server-generated filename
        file_type: this.fileInfo.file_type,
        version: this.fileInfo.version,
        status: PaperStatus.SUBMITTED,
        submitted_by: userId, // Use actual logged-in user ID
        submitted_at: new Date(),
        last_updated: new Date()
      };

      this.paperService.createPaper(newPaper).subscribe({
        next: (savedPaper) => {

          // Steps 2 and 3: co-authors and keywords
          this.saveAuthorsAndKeywords(savedPaper.paper_id!);

          // Immediately switch view and reset loading
          this.currentView = 'dashboard';
          this.loading = false;
          this.resetForm();
          this.showSuccess('Paper submitted');
          this.loadPapers();
        },
        error: (error: HttpErrorResponse) => {
          this.discardUpload(uploadedFilename);
          this.errorMessage = serverMessage(error, 'Failed to submit paper. Please try again.');
          this.loading = false;
        }
      });
    } catch (error) {
      this.errorMessage = this.uploadFailure(error, 'An error occurred during submission.');
      this.loading = false;
    }
  }

  async submitAmendment() {
    try {
      // Step 1: Upload new file if provided
      let uploadedFilename = '';
      if (this.fileInfo.submission_file) {
        uploadedFilename = await this.uploadFile();
      }

      // Step 2: Submit amended paper
      const amendedPaper: PaperAPI = {
        title: this.paperInfo.title,
        abstractText: this.paperInfo.abstractText,
        track_id: this.paperInfo.track_id,
        submission_file: uploadedFilename || undefined,
        file_type: this.fileInfo.file_type
      };

      this.paperService.amendPaper(this.amendingPaperId!, amendedPaper).subscribe({
        next: () => {
          // The wizard showed the co-authors for editing, so the edited list replaces the old one
          this.replaceAuthors(this.amendingPaperId!);

          this.currentView = 'dashboard';
          this.loading = false;
          this.resetForm();
          this.showSuccess('Paper amended and resubmitted');
          this.loadPapers();
        },
        error: (error: HttpErrorResponse) => {
          this.discardUpload(uploadedFilename);
          this.errorMessage = serverMessage(error, 'Failed to amend paper. Please try again.');
          this.loading = false;
        }
      });
    } catch (error) {
      this.errorMessage = this.uploadFailure(error, 'An error occurred during amendment submission.');
      this.loading = false;
    }
  }

  /** The paper it was uploaded for didn't go through, so nothing would ever name the file. */
  private discardUpload(filename: string) {
    if (!filename) return;
    this.paperService.takeBackUpload(filename).subscribe({
      error: (e) => console.error('Could not remove the unused upload:', e)
    });
  }

  /** The server's reason when the file upload was refused (e.g. not a real PDF). */
  private uploadFailure(error: unknown, fallback: string): string {
    return error instanceof HttpErrorResponse ? serverMessage(error, 'The file could not be uploaded.') : fallback;
  }

  private showSuccess(text: string) {
    this.successMessage = text;
    this.errorMessage = '';
  }

  /** Stores the co-authors of a new paper and tags it with the chosen keywords. */
  /** Removes the paper's old co-author rows, then saves the current list (and any new keywords). */
  private replaceAuthors(paperId: number) {
    const authors = [...this.authors];
    const keywords = [...this.selectedKeywords];
    const removals = this.originalAuthorIds.map(id => this.paperService.deleteAuthor(id));
    this.originalAuthorIds = [];
    (removals.length ? forkJoin(removals) : of([])).subscribe({
      next: () => this.saveAuthorsAndKeywords(paperId, authors, keywords),
      error: () => this.errorMessage = "The paper was amended, but its co-authors couldn't be updated. Please try again."
    });
  }

  saveAuthorsAndKeywords(paperId: number, authors = this.authors, keywords = this.selectedKeywords) {
    authors.forEach((author) => {
      const authorData: Author = {
        paper_id: paperId,
        first_name: author.first_name,
        last_name: author.last_name,
        email: author.email,
        affiliation: author.affiliation,
        is_corresponding_author: author.is_corresponding_author,
        author_order: author.author_order
      };
      this.paperService.createAuthor(authorData).subscribe({
        error: (e) => console.error('Error creating author:', e)
      });
    });

    // The server hands back the existing keyword when it is already known
    keywords.forEach(keywordText => {
      const keyword: Keyword = { keyword: keywordText };
      this.paperService.createKeyword(keyword).subscribe({
        next: (k) => {
          if (k.keyword_id != null) {
            this.paperService.linkKeyword(paperId, k.keyword_id).subscribe({
              error: (e) => console.error('Error linking keyword:', e)
            });
          }
        },
        error: (e) => console.error('Error creating keyword:', e)
      });
    });
  }

  resetForm() {
    this.paperInfo = { title: '', abstractText: '', track_id: 0, conference_id: 0 };
    this.authors = [{
      first_name: '', last_name: '', email: '', affiliation: '',
      is_corresponding_author: false, author_order: 1
    }];
    this.fileInfo = { submission_file: null, file_type: 'PDF', version: 1 };
    this.uploadedFileName = '';
    this.selectedKeywords = [];
    this.currentStep = 0;
    this.loading = false;
    this.isAmendment = false;
    this.amendingPaperId = undefined;
  }

  // Paper Actions
  withdrawPaper(id?: number) {
    if (!id) return;
    if (confirm('Are you sure you want to withdraw this paper?')) {
      this.paperService.deletePaper(id).subscribe({
        next: () => {
          this.showSuccess('Paper withdrawn');
          this.loadPapers();
        },
        // e.g. the paper is already with its reviewers
        error: (error: HttpErrorResponse) => {
          this.errorMessage = serverMessage(error, 'The paper could not be withdrawn.');
        }
      });
    }
  }

  readonly PaperStatus = PaperStatus;
  readonly isStatus = isStatus;
  readonly statusLabel = statusLabel;
  readonly tone = statusTone;

  /** Looked up when shown, so it is right whichever of papers and tracks loads first. */
  trackName(trackId?: number): string {
    return this.tracks.find(t => t.track_id === Number(trackId))?.name ?? 'Unknown Track';
  }

  /**
   * A new paper can go only to a conference still taking papers (the server's rule: not finished,
   * last submission day not passed). An amendment stays with the conference it was sent to.
   */
  conferencesOnOffer(): Conference[] {
    if (this.isAmendment) return this.conferences;
    const d = new Date();
    const today = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    return this.conferences.filter(c => {
      const lastDay = c.late_submission_deadline || c.submission_deadline;
      return c.status !== 'completed' && !(lastDay && lastDay.slice(0, 10) < today);
    });
  }

  /** The chosen conference's tracks only. */
  tracksForConference(): Track[] {
    return this.tracks.filter(t => t.conference_id === Number(this.paperInfo.conference_id));
  }

  /** A track from the previous conference can't stay chosen. */
  onConferenceChange(): void {
    if (!this.tracksForConference().some(t => t.track_id === Number(this.paperInfo.track_id))) {
      this.paperInfo.track_id = 0;
    }
  }

  getConferenceName(conferenceId?: number): string {

    if (!conferenceId) {
      return 'N/A';
    }

    const conference = this.conferences.find(c => {
      return c.conference_id == conferenceId; // Use == to handle string/number comparison
    });

    return conference ? conference.title : 'Unknown Conference';
  }
}
