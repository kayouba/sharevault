import { DatePipe } from '@angular/common';
import { Component, inject, input, linkedSignal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { AccessOutcome, IntegrityReport, OUTCOME_LABELS } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { describeAgent } from '../../../shared/user-agent';

@Component({
  selector: 'app-link-access-log',
  imports: [DatePipe, MatButtonModule, MatIconModule, MatProgressBarModule, MatTableModule],
  templateUrl: './link-access-log.html',
  styles: `
    .log { margin-top: 24px; }
    header { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; padding: 20px 24px 12px; }
    h2 { display: flex; align-items: center; gap: 8px; margin: 0; font-size: 1.1rem; font-weight: 600; }
    .hint { margin: 4px 0 0; color: var(--sv-muted); }
    table { width: 100%; }
    .muted { color: var(--sv-muted); }
    code { font-size: 0.8rem; padding: 2px 6px; border-radius: 6px; background: #eef2f7; }
    .banner { display: flex; align-items: center; gap: 8px; margin: 0 24px 16px; padding: 10px 14px; border-radius: 10px; }
    .ok { color: #11683d; background: #e3f6ec; }
    .broken { color: #a32020; background: #fde8e8; font-weight: 500; }
  `,
})
export class LinkAccessLog {
  private readonly links = inject(LinkService);

  readonly linkId = input.required<string>();

  protected readonly columns = ['occurredAt', 'outcome', 'ipHash', 'userAgent'];
  /** Rechargé automatiquement quand on change de lien. */
  protected readonly entries = rxResource({
    params: () => this.linkId(),
    stream: ({ params: linkId }) => this.links.accessLog(linkId),
  });
  /** Remis à zéro quand on change de lien, pour ne jamais afficher le verdict d'un autre lien. */
  protected readonly integrity = linkedSignal<string, IntegrityReport | null>({
    source: this.linkId,
    computation: () => null,
  });

  protected readonly agent = describeAgent;

  protected label(outcome: AccessOutcome): string {
    return OUTCOME_LABELS[outcome];
  }

  protected verify(): void {
    this.links.verifyIntegrity(this.linkId()).subscribe((report) => this.integrity.set(report));
    this.entries.reload();
  }
}
