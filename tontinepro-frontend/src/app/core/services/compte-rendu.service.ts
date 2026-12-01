import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import {
  CompteRenduContenu, CompteRenduResponse, CompteRenduResume, CompteRenduVersion,
} from '../models/compte-rendu.model';

@Injectable({ providedIn: 'root' })
export class CompteRenduService {
  private http = inject(HttpClient);
  private api  = `${environment.apiUrl}/comptes-rendus`;

  lister(tontineId: string) {
    return this.http.get<CompteRenduResume[]>(this.api, { params: new HttpParams().set('tontineId', tontineId) });
  }

  detail(id: string) {
    return this.http.get<CompteRenduResponse>(`${this.api}/${id}`);
  }

  versions(id: string) {
    return this.http.get<CompteRenduVersion[]>(`${this.api}/${id}/versions`);
  }

  creer(tontineId: string, contenu: CompteRenduContenu) {
    return this.http.post<CompteRenduResponse>(this.api, { tontineId, contenu });
  }

  /** 409 si quelqu'un a enregistré depuis `versionAttendue`. */
  modifier(id: string, versionAttendue: number, contenu: CompteRenduContenu) {
    return this.http.put<CompteRenduResponse>(`${this.api}/${id}`, { versionAttendue, contenu });
  }
}
