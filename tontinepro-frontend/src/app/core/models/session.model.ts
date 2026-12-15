export type StatutSession = 'EN_COURS' | 'TERMINEE' | 'ANNULEE';

export interface OrdreBeneficiaireResponse {
  id: string;
  membreId: string;
  membreNom: string;
  membrePrenom: string;
  membreMatricule: string;
  membreStatut: 'ACTIF' | 'SUSPENDU' | 'RETIRE';
  ordre: number;
  dateBenefice: string | null;
  montantRecu: number | null;
  beneficie: boolean;
  /** Avance versée avant l'échéance ; comprise dans montantRecu une fois le tour payé. */
  montantAvance: number | null;
  dateAvance: string | null;
  // ── Moyens de paiement du versement ──
  montantCash: number | null;
  montantOm: number | null;
  montantMomo: number | null;
  refOm: string | null;
  refMomo: string | null;
}

export interface SessionResponse {
  id: string;
  tontineId: string;
  numero: number;
  dateDebut: string;
  dateFin: string | null;
  dateProchaineTontine: string | null;
  statut: StatutSession;
  nombreMembres: number;
  cibleMembres: number | null;
  potReserve: number;
  /** Caisse globale de la tontine à l'ouverture de la session. */
  soldeReporte: number;
  beneficiaires: OrdreBeneficiaireResponse[];
}

export interface CreerSessionRequest {
  tontineId: string;
  dateDebut: string;
  cibleMembres?: number;
  ordreMembreIds?: string[];
}

export interface MiseAJourDateRequest {
  dateProchaineTontine: string;
}

/** montantRecu : total remis au bénéficiaire (avance comprise) ; absent = calculé.
 * Les moyens de paiement détaillent comment le montant a été versé. */
export interface ValiderBeneficeRequest {
  montantRecu?: number | null;
  montantCash?: number | null;
  montantOm?: number | null;
  montantMomo?: number | null;
  refOm?: string | null;
  refMomo?: string | null;
}

export interface ReordonnerBeneficiairesRequest {
  ordreMembreIds: string[];
}

export interface MembreCotisationStatut {
  membreId: string;
  nom: string;
  prenom: string;
  matricule: string;
  statutCotisation: 'PAYEE' | 'EN_ATTENTE' | 'EN_RETARD' | 'ABSENTE';
  cotisationId: string | null;
  /** Montants déjà enregistrés (null si la cotisation n'existe pas encore). */
  montantTontine: number | null;
  montantFondAide: number | null;
  montantRepas: number | null;
  referencePaiement: string | null;
  montantCash: number | null;
  montantMobileMoney: number | null;
}

export interface SessionCotisationsStatutResponse {
  sessionId: string;
  sessionNumero: number;
  mois: number;
  annee: number;
  totalMembres: number;
  nbPayes: number;
  nbEnAttente: number;
  nbEnRetard: number;
  nbAbsents: number;
  complete: boolean;
  montantCotisationDefaut: number | null;
  montantFondAideDefaut: number | null;
  modeContributionAide: string;
  membres: MembreCotisationStatut[];
}

export interface MonBeneficeResponse {
  ordreBeneficiaireId: string;
  sessionId: string;
  sessionNumero: number;
  tontineNom: string;
  ordre: number;
  totalMembres: number;
  dateBenefice: string | null;
  montantRecu: number | null;
}

/** Après son tour : ce que le membre doit cotiser à chaque bénéficiaire suivant. */
export interface MesCotisationsAVenirResponse {
  sessionId: string | null;
  sessionNumero: number | null;
  tontineNom: string;
  /** Faux pour une tontine à lot ou sans session. */
  applicable: boolean;
  aBeneficie: boolean;
  dateMonTour: string | null;
  totalRestant: number;
  echeances: EcheanceCotisation[];
}

export interface EcheanceCotisation {
  ordreBeneficiaireId: string;
  dateTour: string;
  beneficiaireId: string;
  beneficiaire: string;
  /** Montant que ce bénéficiaire a versé au tour du membre (0 s'il n'a rien versé). */
  montant: number;
  /** Le membre a déjà réglé sa cotisation du mois de ce tour. */
  payee: boolean;
}

export interface DetailTourRattrapage {
  numeroTour: number;
  beneficiaireNom: string;
  dateTour: string;
  cotisation: number;
  repas: number;
  total: number;
}

export interface MembreEligibleRetardResponse {
  membreId: string;
  nom: string;
  prenom: string;
  matricule: string;
  toursARattraper: number;
  montantCotisationUnitaire: number;
  montantRepasUnitaire: number;
  montantTotalRattrapage: number;
  tours: DetailTourRattrapage[];
}

export interface InscrireEnRetardResult {
  membreId: string;
  nomMembre: string;
  matricule: string;
  positionDansSession: number;
  dateBeneficePrevue: string | null;
  toursRattrapes: number;
  totalRattrapage: number;
  details: DetailTourRattrapage[];
  sessionMiseAJour: SessionResponse;
}

export interface LigneRapport {
  membreId: string;
  nomPrenom: string;
  matricule: string;
  cotisation: number;
  fond: number;
  repas: number;
  /** Sanctions restant à payer. */
  sanctions: number;
  /** Sanctions réglées pour cette séance (entrent dans la caisse du jour). */
  sanctionsPayees: number;
  montantCash: number | null;
  montantMobileMoney: number | null;
  paye: boolean;
}

export interface ContributeurAideSociale {
  membreId: string;
  nomPrenom: string;
  matricule: string;
  modePaiement: 'MENSUEL' | 'EN_UNE_FOIS' | null;
  montantFond: number;
  paye: boolean;
}

export interface RapportTourResponse {
  sessionId: string;
  sessionNumero: number;
  tontineNom: string;
  dateTour: string | null;
  mois: number;
  annee: number;
  beneficiaireId: string;
  beneficiaireNom: string;
  beneficiaireMatricule: string;
  lignes: LigneRapport[];
  totalCotisations: number;
  totalFond: number;
  totalRepas: number;
  totalSanctions: number;
  totalSanctionsPayees: number;
  totalCash: number;
  totalMobileMoney: number;
  potBrut: number;
  fondBeneficiaire: number;
  cagnotteBeneficiaire: number;
  contributeursSolidaires: ContributeurAideSociale[];
  /** Tontine à lot : un co-bénéficiaire par ligne (vide en mode classique). */
  partsLot?: PartLotRapport[];
  /** Caisse du jour (null si la séance n'est pas dans le journal de caisse). */
  caisse: CaisseSeance | null;
}

/** Caisse d'une séance : fond global avant, entrées, sorties, fond global après. */
export interface CaisseSeance {
  date: string;
  fondAvant: number;
  fondCollecte: number;
  sanctionsPayees: number;
  contributionsAides: number;
  remboursementsPrets: number;
  totalEntrees: number;
  aidesVersees: number;
  pretsDecaisses: number;
  totalSorties: number;
  fondApres: number;
  arrieresRestants: number;
  netEnCaisse: number;
}

/** Évolution du fond de caisse global d'une session, séance par séance. */
export interface JournalCaisse {
  soldeReporte: number;
  seances: CaisseSeance[];
  depuisDerniereSeance: CaisseSeance | null;
  fondCaisseGlobal: number;
  arrieresRestants: number;
  netEnCaisse: number;
}

export interface PartLotRapport {
  membreId: string;
  nomPrenom: string;
  montantMensuel: number;
  partCagnotte: number;
  verse: boolean;
  montantRetenue: number | null;
  montantVerse: number | null;
}

export interface FicheMembreFinSession {
  membreId: string;
  matricule: string;
  nomPrenom: string;
  cotise: number;
  fondAideVerse: number;
  repasVerse: number;
  sanctionsPayees: number;
  sanctionsRestantes: number;
  aBeneficie: boolean;
  dateBenefice: string | null;
  recu: number;
  epargne: number;
  pretEnCours: number;
}

export interface RapportFinSessionResponse {
  sessionId: string;
  sessionNumero: number;
  tontineNom: string;
  dateDebut: string | null;
  dateFin: string | null;
  statut: StatutSession;
  nombreMembres: number;
  nbToursRealises: number;
  nbToursTotal: number;
  totalCotisations: number;
  totalRepas: number;
  totalFondAide: number;
  totalCash: number;
  totalMobileMoney: number;
  totalRedistribue: number;
  soldeFondsSolidarite: number;
  totalEpargne: number;
  pretsTotalDecaisse: number;
  pretsInteretsGeneres: number;
  pretsEnCours: number;
  soldeReporte: number;
  arrieresRestants: number;
  totalSanctionsPayees: number;
  sanctionsRestantes: number;
  caisse: JournalCaisse | null;
  fiches: FicheMembreFinSession[];
}

export interface MoisColonneFondsAide {
  mois: number;
  annee: number;
  total: number;
}

export interface LigneMembreFondsAide {
  membreId: string;
  matricule: string;
  nomPrenom: string;
  typeParticipation: 'TONTINE' | 'AIDE_SOCIALE';
  cellules: number[];   // aligné sur `mois`
  total: number;
  /** Fond versé avant l'application (reprise). */
  anterieur: number;
  /** Part de chaque aide imputée sur le fond du membre — aligné sur `aides`. */
  partsAides: number[];
  totalImpute: number;
  /** Versé (mois + antérieur) − parts imputées ; peut être négatif. */
  solde: number;
  /** Fond prévu pas encore versé (payé au mois ou retenu au bénéfice). */
  fondRestantDu: number;
  /** Parts d'aides imputées, à rattraper en fin de session. */
  aRattraper: number;
}

/** Aide versée sur le fonds pendant la session. */
export interface AideColonneFondsAide {
  aideId: string;
  libelle: string;
  beneficiaire: string;
  datePaiement: string | null;
  partParMembre: number | null;
  totalImpute: number;
}

export interface FondsAideMensuelResponse {
  sessionId: string;
  sessionNumero: number;
  tontineNom: string;
  mois: MoisColonneFondsAide[];
  membres: LigneMembreFondsAide[];
  totalGeneral: number;
  /** Fond prévu par membre pour la session. */
  objectifFond: number;
  aides: AideColonneFondsAide[];
  totalAnterieur: number;
  totalImpute: number;
  totalFondRestantDu: number;
  totalARattraper: number;
}

export interface MonTourResponse {
  sessionId: string;
  sessionNumero: number;
  ordre: number;
  totalMembres: number;
  dateBenefice: string | null;
  beneficie: boolean;
  tontineNom: string;
}

export interface LignePaiementMembre {
  membreId: string;
  matricule: string;
  nomPrenom: string;
  montantTontine: number;
  montantFondAide: number;
  total: number;
  paye: boolean;
}

/** Requête de simulation de tirage au sort (sans persister). */
export interface SimulationTirageRequest {
  tontineId: string;
  dateDebut: string;
  cibleMembres?: number;
}

/** Résultat d'une simulation de tirage au sort pour une session classique. */
export interface SimulationTirageResponse {
  tontineId: string;
  prochainNumeroSession: number;
  dateDebut: string;
  dateFin: string | null;
  nombreMembres: number;
  beneficiaires: OrdreBeneficiaireResponse[];
  /** true si un tirage a déjà été figé pour cette session. */
  dejaFige: boolean;
}

export interface SessionBilanResponse {
  sessionId: string;
  sessionNumero: number;
  nbMembresPayes: number;
  potTontineBrut: number;
  fondsAideCollecte: number;
  beneficiaireId: string | null;
  beneficiaireNom: string | null;
  beneficiairePrenom: string | null;
  beneficiaireMatricule: string | null;
  fondAideAnnuelObligation: number;
  fondAidePayeCetteAnnee: number;
  dettesFondsAide: number;
  potBeneficiaireNet: number;
  lignes: LignePaiementMembre[];
}
