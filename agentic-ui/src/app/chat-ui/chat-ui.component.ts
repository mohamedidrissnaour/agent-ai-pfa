import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  HttpClient,
  HttpDownloadProgressEvent,
  HttpEvent,
  HttpEventType
} from '@angular/common/http';
import { MarkdownComponent } from 'ngx-markdown';

interface PdfAnalysisResponse {
  similarityScore?: number;
  decision?: 'APPROVED' | 'REFUSED' | string;
  reportId?: string;
  reportUrl?: string;
  status: 'CONTRACT' | 'NOT_CONTRACT';
  message?: string | null;
}

@Component({
  selector: 'app-chat-ui',
  standalone: true,
  imports: [CommonModule, FormsModule, MarkdownComponent],
  templateUrl: './chat-ui.component.html',
  styleUrls: ['./chat-ui.component.css']
})
export class ChatUiComponent {
  // Ancien chat (toujours dispo)
  question: string = '';
  response: string = '';

  // État PDF / analyse
  selectedPdf: File | null = null;
  loading = false;
  errorMessage = '';
  isAnalyzing = false;

  similarityScore: number | null = null;
  decision: string | null = null;
  reportUrl: string | null = null;
  status: 'CONTRACT' | 'NOT_CONTRACT' | null = null;

  constructor(private http: HttpClient) {}

  // =========================
  // 🔴 Ancien endpoint /askAgent
  // =========================
  askAgent() {
    this.response = '';

    const url =
      'http://localhost:8091/askAgent?question=' +
      encodeURIComponent(this.question || '');

    this.http
      .get(url, {
        responseType: 'text',
        observe: 'events',
        reportProgress: true
      })
      .subscribe({
        next: (evt: HttpEvent<string>) => {
          if (evt.type === HttpEventType.DownloadProgress) {
            const part = (evt as HttpDownloadProgressEvent).partialText;
            if (typeof part === 'string') {
              this.response = part;
            }
          } else if (evt.type === HttpEventType.Response) {
            this.response = evt.body ?? this.response;
          }
        },
        error: (err) => {
          console.error(err);
          this.response = '❌ Erreur lors de l’appel à /askAgent';
        }
      });
  }

  // =========================
  // 📄 Upload PDF
  // =========================
  onFileSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.selectedPdf = input.files[0];

      // reset de l'état
      this.errorMessage = '';
      this.similarityScore = null;
      this.decision = null;
      this.reportUrl = null;
      this.status = null;
    }
  }

  // =========================
  // 🤖 Appel /agent/analyze-pdf
  // =========================
  analyzePdf() {
    if (!this.selectedPdf) {
      return;
    }

    const formData = new FormData();
    formData.append('file', this.selectedPdf);

    this.isAnalyzing = true;
    this.errorMessage = '';
    this.response = '';
    this.similarityScore = null;
    this.decision = null;
    this.reportUrl = null;
    this.status = null;

    this.http
      .post<PdfAnalysisResponse>(
        'http://localhost:8091/agent/analyze-pdf',
        formData
      )
      .subscribe({
        next: (res) => {
          this.isAnalyzing = false;
          this.status = res.status;

          // Cas NOT_CONTRACT : on affiche juste la carte noire
          if (res.status === 'NOT_CONTRACT') {
            this.similarityScore = null;
            this.decision = null;
            this.reportUrl = null;
            return;
          }

          // Cas CONTRACT : on affiche score + décision + bouton PDF
          this.similarityScore = res.similarityScore ?? null;
          this.decision = res.decision ?? null;

          if (res.reportUrl) {
            this.reportUrl = res.reportUrl;
          } else if (res.reportId) {
            this.reportUrl =
              'http://localhost:8091/agent/report/' + res.reportId;
          }
        },
        error: (err) => {
          this.isAnalyzing = false;
          console.error(err);
          this.errorMessage = '❌ Erreur pendant l’analyse du PDF';
        }
      });
  }

  // =========================
  // 📥 Téléchargement du rapport
  // =========================
  downloadReport() {
    if (!this.reportUrl) {
      return;
    }
    window.open(this.reportUrl, '_blank');
  }
}
