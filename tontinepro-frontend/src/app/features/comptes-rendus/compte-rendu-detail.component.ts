import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CompteRenduService } from '../../core/services/compte-rendu.service';
import { TontineContextService } from '../../core/services/tontine-context.service';
import {
  CompteRenduContenu, CompteRenduResponse, CompteRenduVersion,
} from '../../core/models/compte-rendu.model';

/**
 * Compte rendu d'une séance : lecture pour tous les membres, rédaction et
 * modification pour le bureau, consultation des versions précédentes.
 * Route `comptes-rendus/nouveau` pour en rédiger un.
 */
@Component({
  selector: 'app-compte-rendu-detail',
  imports: [RouterLink, FormsModule],
  templateUrl: './compte-rendu-detail.component.html',
})
export class CompteRenduDetailComponent implements OnInit {
  auth = inject(AuthService);
  private svc = inject(CompteRenduService);
  private ctx = inject(TontineContextService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  cr = signal<CompteRenduResponse | null>(null);
  versions = signal<CompteRenduVersion[]>([]);
  /** Version précédente affichée à la place de la version courante. */
  versionAffichee = signal<CompteRenduVersion | null>(null);
  afficherVersions = signal(false);

  nouveau = signal(false);
  edition = signal(false);
  loading = signal(true);
  saving = signal(false);
  error = signal('');
  /** Quelqu'un a enregistré pendant l'édition : on garde la saisie et on propose de recharger. */
  conflit = signal('');

  form: CompteRenduContenu = CompteRenduDetailComponent.vide();

  /** Ce qui est affiché en lecture : une ancienne version, ou la version courante. */
  contenu = computed<CompteRenduContenu | null>(() => this.versionAffichee() ?? this.cr());

  ngOnInit(): void {
    this.ctx.init();
    const id = this.route.snapshot.paramMap.get('id');
    if (!id || id === 'nouveau') {
      this.nouveau.set(true);
      this.edition.set(true);
      this.loading.set(false);
      return;
    }
    this.charger(id);
  }

  charger(id: string): void {
    this.loading.set(true);
    this.error.set('');
    this.svc.detail(id).subscribe({
      next: cr => {
        this.cr.set(cr);
        this.versionAffichee.set(null);
        this.loading.set(false);
        this.svc.versions(id).subscribe({ next: v => this.versions.set(v), error: () => {} });
      },
      error: e => {
        this.error.set(e.error?.detail ?? e.error?.message ?? 'Compte rendu introuvable.');
        this.loading.set(false);
      },
    });
  }

  modifier(): void {
    const cr = this.cr();
    if (!cr) return;
    this.form = {
      dateSeance: cr.dateSeance, lieu: cr.lieu, nombrePresents: cr.nombrePresents,
      deroulement: cr.deroulement, decisions: cr.decisions, divers: cr.divers,
    };
    this.versionAffichee.set(null);
    this.conflit.set('');
    this.error.set('');
    this.edition.set(true);
  }

  annuler(): void {
    if (this.nouveau()) {
      this.router.navigate(['/comptes-rendus']);
      return;
    }
    this.edition.set(false);
    this.conflit.set('');
    this.error.set('');
  }

  enregistrer(): void {
    if (!this.form.dateSeance) {
      this.error.set('Indiquez la date de la séance.');
      return;
    }
    const tontineId = this.ctx.tontineCouranteId();
    if ((this.nouveau() || !this.cr()) && !tontineId) {
      this.error.set("Choisissez d'abord une tontine.");
      return;
    }
    this.saving.set(true);
    this.error.set('');
    this.conflit.set('');

    const cr = this.cr();
    const appel = this.nouveau() || !cr
      ? this.svc.creer(tontineId!, this.form)
      : this.svc.modifier(cr.id, cr.version, this.form);

    appel.subscribe({
      next: r => {
        this.saving.set(false);
        this.edition.set(false);
        if (this.nouveau()) {
          this.nouveau.set(false);
          this.router.navigate(['/comptes-rendus', r.id], { replaceUrl: true });
        }
        this.cr.set(r);
        this.svc.versions(r.id).subscribe({ next: v => this.versions.set(v), error: () => {} });
      },
      error: e => {
        this.saving.set(false);
        const msg = e.error?.detail ?? e.error?.message ?? 'Enregistrement impossible.';
        if (e.status === 409 && !this.nouveau()) this.conflit.set(msg);
        else this.error.set(msg);
      },
    });
  }

  /** Après un conflit : recharge la version enregistrée par l'autre personne (la saisie en cours est perdue). */
  rechargerApresConflit(): void {
    const cr = this.cr();
    this.edition.set(false);
    this.conflit.set('');
    if (cr) this.charger(cr.id);
  }

  voirVersion(v: CompteRenduVersion): void {
    const cr = this.cr();
    this.versionAffichee.set(cr && v.version === cr.version ? null : v);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  imprimer(): void {
    window.print();
  }

  formatDate(d: string | null | undefined): string {
    if (!d) return '—';
    return new Date(d).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  }

  formatDateHeure(d: string | null | undefined): string {
    if (!d) return '—';
    return new Date(d).toLocaleString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  }

  private static vide(): CompteRenduContenu {
    return {
      dateSeance: new Date().toISOString().slice(0, 10),
      lieu: null, nombrePresents: null, deroulement: null, decisions: null, divers: null,
    };
  }
}
