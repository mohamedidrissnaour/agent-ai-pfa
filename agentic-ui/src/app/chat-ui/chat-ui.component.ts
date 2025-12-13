import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  HttpClient,
  HttpDownloadProgressEvent,
  HttpEvent,
  HttpEventType
} from '@angular/common/http';
import {MarkdownComponent} from "ngx-markdown";

@Component({
  selector: 'app-chat-ui',
  standalone: true,
  imports: [CommonModule, FormsModule, MarkdownComponent],
  templateUrl: './chat-ui.component.html',
  styleUrls: ['./chat-ui.component.css'] // <- styleUrls (avec s)
})
export class ChatUiComponent {
  question: string = '';
  response: string = '';


  selectedPdf: File | null = null;


  constructor(private http: HttpClient) {}

  askAgent() {
    this.response = ''; // reset

    const url =
      'http://localhost:8091/askAgent?question=' + encodeURIComponent(this.question || '');

    this.http
      .get(url, {
        responseType: 'text',
        observe: 'events',
        reportProgress: true
      })
      .subscribe({
        next: (evt: HttpEvent<string>) => {
          if (evt.type === HttpEventType.DownloadProgress) {
            // texte partiel pendant le téléchargement (si dispo)
            const part = (evt as HttpDownloadProgressEvent).partialText;
            if (typeof part === 'string') {
              this.response = part; // <= ASSIGNATION (pas ==)
            }
          } else if (evt.type === HttpEventType.Response) {
            // réponse finale
            this.response = evt.body ?? this.response;
          }
        },
        error: (err) => {
          console.error(err);
          this.response = '❌ Erreur lors de l’appel à /askAgent';
        }
      });


  }



}
