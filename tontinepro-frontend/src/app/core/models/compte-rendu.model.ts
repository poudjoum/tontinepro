/** Champs rédigés d'un compte rendu de séance. */
export interface CompteRenduContenu {
  dateSeance: string;
  lieu: string | null;
  nombrePresents: number | null;
  deroulement: string | null;
  decisions: string | null;
  divers: string | null;
}

/** Ligne de l'archive. */
export interface CompteRenduResume {
  id: string;
  dateSeance: string;
  lieu: string | null;
  nombrePresents: number | null;
  version: number;
  modifieLe: string;
  modifiePar: string | null;
}

export interface CompteRenduResponse extends CompteRenduContenu {
  id: string;
  tontineId: string;
  version: number;
  creeLe: string;
  modifieLe: string;
  modifiePar: string | null;
  /** Rapport de tour chiffré du même jour, s'il y en a un. */
  sessionId: string | null;
  ordreBeneficiaireId: string | null;
}

export interface CompteRenduVersion extends CompteRenduContenu {
  version: number;
  modifieLe: string;
  modifiePar: string | null;
}
