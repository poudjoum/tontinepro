import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

interface AdminCard {
  title: string;
  desc: string;
  route: string;
  icon: string;
  color: string;
}

@Component({
  selector: 'app-admin',
  imports: [RouterLink],
  template: `
    <div class="space-y-4">
      <h1 class="text-xl font-bold text-gray-900">Administration</h1>

      <!-- Démarrage rapide -->
      <a routerLink="/admin/onboarding"
         class="block bg-gradient-to-r from-primary-600 to-primary-700 rounded-xl p-4 text-white shadow">
        <div class="flex items-center gap-3">
          <span class="text-3xl">🚀</span>
          <div>
            <p class="font-bold text-sm">Guide de démarrage</p>
            <p class="text-xs text-primary-200 mt-0.5">
              Documents, configuration, membres, bureau, session
            </p>
          </div>
          <svg class="w-5 h-5 text-primary-200 ml-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"/>
          </svg>
        </div>
      </a>

      <div class="grid grid-cols-2 gap-3">
        @for (card of cards; track card.route) {
          <a [routerLink]="card.route"
             class="bg-white rounded-xl p-4 shadow-sm border border-gray-100 flex flex-col gap-2 active:scale-95 transition-transform">
            <div [class]="'w-10 h-10 rounded-lg flex items-center justify-center ' + card.color">
              <span class="text-xl">{{ card.icon }}</span>
            </div>
            <div>
              <p class="text-sm font-semibold text-gray-900">{{ card.title }}</p>
              <p class="text-[11px] text-gray-500 leading-snug mt-0.5">{{ card.desc }}</p>
            </div>
          </a>
        }
      </div>
    </div>
  `,
})
export class AdminComponent {
  cards: AdminCard[] = [
    {
      title: 'Configuration',
      desc: 'Taux, périodes, fonds d\'aide',
      route: '/admin/configuration',
      icon: '⚙️',
      color: 'bg-blue-50',
    },
    {
      title: 'Documents',
      desc: 'Statuts, règlement intérieur',
      route: '/admin/documents-tontine',
      icon: '📄',
      color: 'bg-gray-50',
    },
    {
      title: 'Membres',
      desc: 'Gérer les membres et fonctions',
      route: '/admin/membres',
      icon: '👥',
      color: 'bg-green-50',
    },
    {
      title: 'Invitations',
      desc: 'Liens d\'adhésion',
      route: '/admin/invitations',
      icon: '🔗',
      color: 'bg-purple-50',
    },
    {
      title: 'Absences',
      desc: 'Enregistrer les absences',
      route: '/admin/absences',
      icon: '📋',
      color: 'bg-yellow-50',
    },
    {
      title: 'Sanctions',
      desc: 'Amendes et pénalités',
      route: '/admin/sanctions',
      icon: '⚠️',
      color: 'bg-red-50',
    },
    {
      title: 'Sessions',
      desc: 'Rotation et bénéficiaires',
      route: '/admin/sessions',
      icon: '🔄',
      color: 'bg-teal-50',
    },
    {
      title: 'Demandes',
      desc: 'Adhésions à approuver',
      route: '/admin/demandes',
      icon: '📨',
      color: 'bg-orange-50',
    },
    {
      title: 'Comptes rendus',
      desc: 'Rédiger et archiver les séances',
      route: '/comptes-rendus',
      icon: '📝',
      color: 'bg-violet-50',
    },
    {
      title: 'Rapports',
      desc: 'PDF et Excel',
      route: '/rapports',
      icon: '📊',
      color: 'bg-indigo-50',
    },
    {
      title: 'Rattrapage',
      desc: 'Importer l\'historique d\'une session',
      route: '/admin/historique-import',
      icon: '📤',
      color: 'bg-cyan-50',
    },
    {
      title: 'Reprendre en cours',
      desc: 'Tontine démarrée hors app : rattrapage guidé mois par mois',
      route: '/admin/reprise-session',
      icon: '⏪',
      color: 'bg-lime-50',
    },
    {
      title: 'Tontine à lot',
      desc: 'Mises, cagnotte et lots partageables',
      route: '/admin/tontine-lot',
      icon: '🎲',
      color: 'bg-fuchsia-50',
    },
    {
      title: 'Fonds d\'aide',
      desc: 'Fonds collectés mois par mois (session en cours)',
      route: '/admin/fonds-aide',
      icon: '🤝',
      color: 'bg-indigo-50',
    },
    {
      title: 'Fond de caisse antérieur',
      desc: 'Fond déjà versé par chaque membre avant l\'application',
      route: '/admin/fonds-caisse-anterieur',
      icon: '💰',
      color: 'bg-amber-50',
    },
    {
      title: 'Arriérés',
      desc: 'Fonds non cotisé par un membre avant l\'application',
      route: '/admin/arrieres',
      icon: '🧾',
      color: 'bg-red-50',
    },
    {
      title: 'Barème des aides',
      desc: 'Rubriques et montants du règlement intérieur',
      route: '/admin/bareme-aide',
      icon: '📋',
      color: 'bg-rose-50',
    },
    {
      title: 'Collecte des aides',
      desc: 'Matrice membres × aides en cours de collecte',
      route: '/tresorerie/collecte',
      icon: '🧮',
      color: 'bg-emerald-50',
    },
  ];
}
