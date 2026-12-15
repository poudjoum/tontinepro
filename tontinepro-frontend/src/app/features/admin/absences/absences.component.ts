import { Component, OnInit, signal, inject, effect, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AbsenceService } from '../../../core/services/absence.service';
import { SanctionService } from '../../../core/services/sanction.service';
import { SanctionResponse } from '../../../core/models/sanction.model';
import { MembreService } from '../../../core/services/membre.service';
import { TontineService } from '../../../core/services/tontine.service';
import { TontineContextService } from '../../../core/services/tontine-context.service';
import { AbsenceResponse, AppelPresenceResult } from '../../../core/models/absence.model';
import { MembreResponse } from '../../../core/models/membre.model';
import { TontineResponse } from '../../../core/models/tontine.model';

type Mode = 'absence' | 'appel';

@Component({
  selector: 'app-absences',
  imports: [FormsModule],
  templateUrl: './absences.component.html',
})
export class AbsencesComponent implements OnInit {
  private absSvc  = inject(AbsenceService);
  private sanctSvc = inject(SanctionService);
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
  absences  = signal<AbsenceResponse[]>([]);
  loading   = signal(true);
  saving    = signal(false);
  error     = signal('');
  success   = signal('');
  mode      = signal<Mode>('appel');

  tontineId  = '';

  // Formulaire absence individuelle
  form = {
    membreId: '',
    dateReunion: new Date().toISOString().split('T')[0],
    justifiee: false,
    motif: '',
  };

  // Appel de présence groupé
  appelDate       = new Date().toISOString().split('T')[0];
  presentsSet     = new Set<string>();
  appelResult     = signal<AppelPresenceResult | null>(null);

  // Sanctions d'absence de la réunion, encaissables pendant l'appel
  sanctions       = signal<SanctionResponse[]>([]);
  reglementOuvert = signal<string | null>(null);
  reglement       = { montant: 0, date: '' };
  erreurReglement = signal('');
  aujourdhui      = new Date().toLocaleDateString('en-CA');

  ngOnInit(): void {
    this.ctx.init();
    if (!this.ctx.tontineCouranteId()) this.loading.set(false);
  }

  charger(): void {
    if (!this.tontineId) return;
    this.loading.set(true);
    this.mbrSvc.getAll(this.tontineId, 'ACTIF').subscribe(m => {
      this.membres.set(m);
      this.initialiserPresences();
    });
    this.absSvc.lister(this.tontineId).subscribe({
      next: a => { this.absences.set(a); this.initialiserPresences(); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
    this.sanctSvc.lister(this.tontineId).subscribe({
      next: s => this.sanctions.set(s),
      error: () => this.sanctions.set([]),
    });
  }

  // ── Encaissement des sanctions d'absence ──────────────────────────────

  /** Sanctions générées par les absences de la réunion du jour de l'appel. */
  sanctionsReunion(): SanctionResponse[] {
    const absencesDuJour = new Set(
      this.absences().filter(a => a.dateReunion === this.appelDate).map(a => a.id));
    return this.sanctions().filter(s =>
      s.typeSanction === 'ABSENCE_REUNION' && s.referenceId != null && absencesDuJour.has(s.referenceId));
  }

  ouvrirReglement(s: SanctionResponse): void {
    this.reglementOuvert.set(s.id);
    // Payée pendant la réunion : datée du jour de la réunion (jamais dans le futur)
    const date = this.appelDate && this.appelDate <= this.aujourdhui ? this.appelDate : this.aujourdhui;
    this.reglement = { montant: s.resteAPayer, date };
    this.erreurReglement.set('');
  }

  encaisser(s: SanctionResponse): void {
    this.saving.set(true);
    this.erreurReglement.set('');
    this.sanctSvc.regler(s.id, { montant: this.reglement.montant, dateReglement: this.reglement.date || undefined })
      .subscribe({
        next: updated => {
          this.sanctions.update(list => list.map(x => x.id === updated.id ? updated : x));
          this.reglementOuvert.set(null);
          this.saving.set(false);
        },
        error: e => {
          this.erreurReglement.set(e.error?.detail ?? e.error?.message ?? 'Erreur lors du règlement');
          this.saving.set(false);
        },
      });
  }

  fcfa(n: number): string {
    return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 }).format(n) + ' FCFA';
  }

  // ── Absence individuelle ──────────────────────────────────────────────

  enregistrer(): void {
    this.saving.set(true);
    this.error.set(''); this.success.set('');
    this.absSvc.enregistrer({ ...this.form }).subscribe({
      next: abs => {
        this.absences.update(list => [abs, ...list]);
        this.success.set(`Absence enregistrée${!this.form.justifiee ? ' — sanction générée automatiquement' : ''}.`);
        this.form.membreId = ''; this.form.motif = '';
        this.saving.set(false);
      },
      error: e => {
        this.error.set(e.error?.detail ?? e.error?.message ?? 'Erreur');
        this.saving.set(false);
      },
    });
  }

  // ── Appel de présence groupé ──────────────────────────────────────────

  /** Membres dont l'absence est déjà enregistrée pour la réunion de l'appel. */
  absentsEnregistres(): Set<string> {
    return new Set(this.absences().filter(a => a.dateReunion === this.appelDate).map(a => a.membreId));
  }

  dejaAbsent(membreId: string): boolean {
    return this.absentsEnregistres().has(membreId);
  }

  /**
   * Présences de la réunion choisie : les absences déjà enregistrées pour cette date
   * restent absentes, les autres membres sont présents par défaut.
   */
  initialiserPresences(): void {
    const absents = this.absentsEnregistres();
    this.presentsSet = new Set(this.membres().filter(m => !absents.has(m.id)).map(m => m.id));
  }

  changerDate(date: string): void {
    this.appelDate = date;
    this.appelResult.set(null);
    this.reglementOuvert.set(null);
    this.initialiserPresences();
  }

  togglePresent(membreId: string): void {
    // Une absence enregistrée ne s'annule pas depuis l'appel
    if (this.dejaAbsent(membreId)) return;
    if (this.presentsSet.has(membreId)) {
      this.presentsSet.delete(membreId);
    } else {
      this.presentsSet.add(membreId);
    }
  }

  estPresent(membreId: string): boolean {
    return this.presentsSet.has(membreId);
  }

  tousPresents(): void {
    this.initialiserPresences();
  }

  tousAbsents(): void {
    this.presentsSet = new Set();
  }

  lancerAppel(): void {
    this.saving.set(true);
    this.error.set(''); this.success.set(''); this.appelResult.set(null);
    this.absSvc.appelPresence({
      tontineId: this.tontineId,
      dateReunion: this.appelDate,
      membresPresentsIds: [...this.presentsSet],
    }).subscribe({
      next: result => {
        this.appelResult.set(result);
        this.charger();
        this.success.set(
          `Appel terminé : ${result.presentsCount} présent(s), ${result.absentsCount} absent(s), ${result.sanctionsGenerees} sanction(s) générée(s).`
        );
        this.saving.set(false);
      },
      error: e => {
        this.error.set(e.error?.detail ?? e.error?.message ?? 'Erreur lors de l\'appel');
        this.saving.set(false);
      },
    });
  }

  nomMembre(id: string): string {
    const m = this.membres().find(m => m.id === id);
    return m ? `${m.prenom} ${m.nom}` : id;
  }
}
