import { Component, OnInit, signal, inject, computed, effect, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SanctionService } from '../../../core/services/sanction.service';
import { MembreService } from '../../../core/services/membre.service';
import { TontineService } from '../../../core/services/tontine.service';
import { TontineContextService } from '../../../core/services/tontine-context.service';
import { SanctionResponse, TypeSanction } from '../../../core/models/sanction.model';
import { TontineResponse } from '../../../core/models/tontine.model';
import { MembreResponse } from '../../../core/models/membre.model';

@Component({
  selector: 'app-sanctions',
  imports: [FormsModule],
  templateUrl: './sanctions.component.html',
})
export class SanctionsComponent implements OnInit {
  private svc     = inject(SanctionService);
  private mbrSvc  = inject(MembreService);
  private tontSvc = inject(TontineService);
  private ctx     = inject(TontineContextService);

  constructor() {
    effect(() => {
      const id = this.ctx.tontineCouranteId();
      this.tontines.set(this.ctx.tontines());
      if (id) { this.tontineId = id; untracked(() => this.charger()); }
    });
  }

  tontines  = signal<TontineResponse[]>([]);
  membres   = signal<MembreResponse[]>([]);
  sanctions = signal<SanctionResponse[]>([]);
  loading   = signal(true);
  saving    = signal(false);
  error     = signal('');
  success   = signal('');
  filtrePayee = signal<boolean | undefined>(undefined);

  tontineId = '';
  form = {
    membreId: '',
    typeSanction: 'AUTRE' as TypeSanction,
    montant: 0,
    motif: '',
  };

  types: { value: TypeSanction; label: string }[] = [
    { value: 'ABSENCE_REUNION',     label: 'Absence à une réunion' },
    { value: 'RETARD_COTISATION',   label: 'Retard de cotisation' },
    { value: 'RETARD_REUNION_T1',   label: 'Retard réunion — tranche 1' },
    { value: 'RETARD_REUNION_T2',   label: 'Retard réunion — tranche 2' },
    { value: 'RETARD_REUNION_T3',   label: 'Retard réunion — tranche 3' },
    { value: 'ECHEC_TONTINE_AVANT', label: 'Échec tontine (avant bénéfice)' },
    { value: 'ECHEC_TONTINE_APRES', label: 'Échec tontine (après bénéfice)' },
    { value: 'TROUBLE_BAGARRE',     label: 'Trouble — bagarre' },
    { value: 'TROUBLE_ENGUEULADE',  label: 'Trouble — engueulade' },
    { value: 'TROUBLE_INSULTE',     label: 'Trouble — insulte' },
    { value: 'AUTRE',               label: 'Autre' },
  ];

  total = computed(() =>
    this.sanctions().reduce((sum, s) => sum + (s.resteAPayer ?? 0), 0)
  );

  /** Règlement en cours de saisie : une seule sanction à la fois. */
  reglementOuvert = signal<string | null>(null);
  reglement = { montant: 0, date: '' };
  erreurReglement = signal('');
  aujourdhui = new Date().toLocaleDateString('en-CA');

  ngOnInit(): void {
    this.ctx.init();
    if (!this.ctx.tontineCouranteId()) this.loading.set(false);
  }

  charger(): void {
    if (!this.tontineId) return;
    this.loading.set(true);
    this.mbrSvc.getAll(this.tontineId).subscribe(m => this.membres.set(m));
    this.svc.lister(this.tontineId, this.filtrePayee()).subscribe({
      next: s => { this.sanctions.set(s); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  creer(): void {
    this.saving.set(true);
    this.error.set('');
    this.success.set('');
    this.svc.creer({ ...this.form }).subscribe({
      next: s => {
        this.sanctions.update(list => [s, ...list]);
        this.success.set('Sanction créée.');
        this.form.membreId = '';
        this.form.montant = 0;
        this.form.motif = '';
        this.saving.set(false);
      },
      error: e => {
        this.error.set(e.error?.detail ?? e.error?.message ?? 'Erreur création');
        this.saving.set(false);
      },
    });
  }

  ouvrirReglement(s: SanctionResponse): void {
    this.reglementOuvert.set(s.id);
    this.reglement = { montant: s.resteAPayer, date: this.aujourdhui };
    this.erreurReglement.set('');
  }

  /** Encaisse un règlement partiel ou total, daté du jour où l'argent a été reçu. */
  encaisser(s: SanctionResponse): void {
    this.saving.set(true);
    this.erreurReglement.set('');
    this.svc.regler(s.id, { montant: this.reglement.montant, dateReglement: this.reglement.date || undefined })
      .subscribe({
        next: updated => {
          this.remplacer(updated);
          this.reglementOuvert.set(null);
          this.saving.set(false);
        },
        error: e => {
          this.erreurReglement.set(e.error?.detail ?? e.error?.message ?? 'Erreur lors du règlement');
          this.saving.set(false);
        },
      });
  }

  annulerReglement(s: SanctionResponse, reglementId: string): void {
    this.svc.annulerReglement(s.id, reglementId).subscribe({
      next: updated => this.remplacer(updated),
      error: e => this.error.set(e.error?.detail ?? e.error?.message ?? "Erreur lors de l'annulation"),
    });
  }

  private remplacer(updated: SanctionResponse): void {
    this.sanctions.update(list => list.map(s => s.id === updated.id ? updated : s));
  }

  formatDate(d: string): string {
    return new Date(d + 'T00:00:00').toLocaleDateString('fr-FR');
  }

  fcfa(n: number): string {
    return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 }).format(n) + ' FCFA';
  }

  labelType(t: TypeSanction): string {
    return this.types.find(x => x.value === t)?.label ?? t;
  }
}
