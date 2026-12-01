import { Component, OnInit, effect, inject, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CompteRenduService } from '../../core/services/compte-rendu.service';
import { TontineContextService } from '../../core/services/tontine-context.service';
import { CompteRenduResume } from '../../core/models/compte-rendu.model';

/** Archive des comptes rendus de séance de la tontine courante. */
@Component({
  selector: 'app-comptes-rendus',
  imports: [RouterLink],
  templateUrl: './comptes-rendus.component.html',
})
export class ComptesRendusComponent implements OnInit {
  auth = inject(AuthService);
  private svc = inject(CompteRenduService);
  private ctx = inject(TontineContextService);

  comptesRendus = signal<CompteRenduResume[]>([]);
  loading = signal(true);
  error = signal('');

  constructor() {
    effect(() => {
      const id = this.ctx.tontineCouranteId();
      if (id) untracked(() => this.charger(id));
    });
  }

  ngOnInit(): void {
    this.ctx.init();
    if (!this.ctx.tontineCouranteId()) this.loading.set(false);
  }

  charger(tontineId: string): void {
    this.loading.set(true);
    this.error.set('');
    this.svc.lister(tontineId).subscribe({
      next: l => { this.comptesRendus.set(l); this.loading.set(false); },
      error: e => {
        this.error.set(e.error?.detail ?? e.error?.message ?? 'Impossible de charger les comptes rendus.');
        this.loading.set(false);
      },
    });
  }

  formatDate(d: string | null | undefined): string {
    if (!d) return '—';
    return new Date(d).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  }

  formatDateCourte(d: string | null | undefined): string {
    if (!d) return '—';
    return new Date(d).toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }
}
