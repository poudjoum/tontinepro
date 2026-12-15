package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.cotisation.dto.CotisationResponse;
import com.tontinepro.tontinepro_backend.api.rapport.builder.RapportFinSessionPdfBuilder;
import com.tontinepro.tontinepro_backend.api.session.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sessions")
@RequiredArgsConstructor
@Tag(name = "Sessions de tontine")
public class SessionController {

    private final SessionService sessionService;
    private final CotisationsAVenirService cotisationsAVenirService;
    private final RapportFinSessionPdfBuilder rapportFinSessionPdfBuilder;
    private final com.tontinepro.tontinepro_backend.api.rapport.builder.FondsAideMensuelPdfBuilder fondsAideMensuelPdfBuilder;

    @PostMapping("/simuler-tirage")
    @PreAuthorize("@sec.gere(authentication.name, #request.tontineId())")
    @Operation(summary = "Simuler un tirage au sort pour une session de tontine classique sans persister. "
            + "Permet de previsualiser l'ordre aleatoire des beneficiaires avant la creation de la session. "
            + "Le tirage peut etre relance autant de fois que souhaite avant la creation effective.")
    public SimulationTirageResponse simulerTirage(@Valid @RequestBody SimulationTirageRequest request) {
        return sessionService.simulerTirage(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gere(authentication.name, #request.tontineId())")
    @Operation(summary = "Creer une nouvelle session de tontine")
    public SessionResponse creerSession(@Valid @RequestBody CreerSessionRequest request) {
        return sessionService.creerSession(request);
    }

    @PreAuthorize("@sec.membreOuGere(authentication.name, #tontineId)")
    @GetMapping
    @Operation(summary = "Lister les sessions d'une tontine")
    public List<SessionResponse> listerSessions(@RequestParam UUID tontineId) {
        return sessionService.listerSessions(tontineId);
    }

    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.session(#id))")
    @GetMapping("/{id}")
    @Operation(summary = "Details d'une session avec la liste ordonnee des beneficiaires")
    public SessionResponse getById(@PathVariable UUID id) {
        return sessionService.getById(id);
    }

    /** Calendrier d'echéances complet d'une session */
    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.session(#id))")
    @GetMapping("/{id}/echeancier")
    @Operation(summary = "Calendrier d'echeances de la session (tous les beneficiaires avec dates)")
    public List<OrdreBeneficiaireResponse> echeancier(@PathVariable UUID id) {
        return sessionService.echeancier(id);
    }

    /** Mon tour — vue membre */
    @GetMapping("/mon-tour")
    @Operation(summary = "Ma date de passage dans la session en cours (vue membre) — tontine courante si tontineId fourni")
    public MonTourResponse monTour(@AuthenticationPrincipal UserDetails principal,
                                   @RequestParam(required = false) UUID tontineId) {
        return sessionService.monTour(principal.getUsername(), tontineId);
    }

    @PatchMapping("/{id}/prochaine-date")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Mettre a jour la prochaine date de tontine (mode DATE_MANUELLE)")
    public SessionResponse mettreAJourProchainDate(
            @PathVariable UUID id,
            @Valid @RequestBody MiseAJourDateRequest request) {
        return sessionService.mettreAJourProchainDate(id, request);
    }

    /** Modifier la date de benefice d'un membre specifique */
    @PatchMapping("/{id}/beneficiaires/{ordreBeneficiaireId}/date")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Modifier la date de passage d'un beneficiaire (avant echeance)")
    public SessionResponse mettreAJourDateBenefice(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId,
            @Valid @RequestBody MettreAJourDateBeneficeRequest request) {
        return sessionService.mettreAJourDateBenefice(id, ordreBeneficiaireId, request);
    }

    @PatchMapping("/{id}/beneficiaires/{ordreBeneficiaireId}/montant-recu")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Corriger le montant reellement remis pour un tour deja paye (sans renvoyer le rapport)")
    public SessionResponse corrigerMontantRecu(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId,
            @Valid @RequestBody CorrigerMontantRecuRequest request) {
        return sessionService.corrigerMontantRecu(id, ordreBeneficiaireId, request.montantRecu());
    }

    @PatchMapping("/{id}/beneficiaires/{ordreBeneficiaireId}/avance")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Enregistrer ou supprimer une avance sur un tour pas encore paye")
    public SessionResponse enregistrerAvance(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId,
            @Valid @RequestBody AvanceTourRequest request) {
        return sessionService.enregistrerAvance(id, ordreBeneficiaireId, request.montant(), request.dateAvance());
    }

    @PatchMapping("/{id}/solde-reporte")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Enregistrer le solde reporte : caisse globale de la tontine a l'ouverture de la session")
    public SessionResponse enregistrerSoldeReporte(
            @PathVariable UUID id,
            @Valid @RequestBody SoldeReporteRequest request) {
        return sessionService.enregistrerSoldeReporte(id, request.montant());
    }

    @PatchMapping("/{id}/beneficiaires/reordonner")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Reordonner la liste des beneficiaires d'une session")
    public SessionResponse reordonnerBeneficiaires(
            @PathVariable UUID id,
            @Valid @RequestBody ReordonnerBeneficiairesRequest request) {
        return sessionService.reordonnerBeneficiaires(id, request);
    }

    @GetMapping("/{id}/bilan")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Bilan financier : pot tontine, fonds collecte, deduction beneficiaire")
    public SessionBilanResponse calculerBilan(@PathVariable UUID id) {
        return sessionService.calculerBilan(id);
    }

    @PostMapping("/{id}/recalibrer")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Ajouter les nouveaux membres a la session et recalculer dateFin")
    public SessionResponse recalibrerMembres(@PathVariable UUID id) {
        return sessionService.recalibrerMembres(id);
    }

    @PostMapping("/{id}/saisir-paiements-seance")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Saisie groupée des paiements d'une séance (cotisation + fonds du mois) par le Secrétaire")
    public SaisieSeanceResult saisirPaiementsSeance(
            @PathVariable UUID id,
            @Valid @RequestBody SaisirPaiementsSeanceRequest request
    ) {
        return sessionService.saisirPaiementsSeance(id, request);
    }

    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Clôturer une session (passe à TERMINEE). forcer=true permet de clôturer même si des membres n'ont pas bénéficié")
    public SessionResponse cloturerSession(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean forcer) {
        return sessionService.cloturerSession(id, forcer);
    }

    @GetMapping("/mes-benefices")
    @Operation(summary = "Historique des bénéfices reçus par le membre connecté")
    public List<MonBeneficeResponse> mesBenefices(@AuthenticationPrincipal UserDetails principal,
                                                  @RequestParam(required = false) UUID tontineId) {
        return sessionService.mesBenefices(principal.getUsername(), tontineId);
    }

    @GetMapping("/mes-cotisations-a-venir")
    @Operation(summary = "Après son tour : ce que le membre connecté doit cotiser à chaque bénéficiaire suivant "
            + "(le montant que ce bénéficiaire lui a versé lors de son tour)")
    public MesCotisationsAVenirResponse mesCotisationsAVenir(@AuthenticationPrincipal UserDetails principal,
                                                             @RequestParam(required = false) UUID tontineId) {
        return cotisationsAVenirService.mesCotisationsAVenir(principal.getUsername(), tontineId);
    }

    @PostMapping("/{id}/generer-cotisations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Générer les cotisations EN_ATTENTE pour tous les membres de la session (idempotent). "
            + "mois/annee optionnels : par défaut le mois de début de session (utilisés par la reprise mois par mois).")
    public List<CotisationResponse> genererCotisations(
            @PathVariable UUID id,
            @RequestParam(required = false) Short mois,
            @RequestParam(required = false) Short annee) {
        return sessionService.genererCotisations(id, mois, annee);
    }

    @GetMapping("/{id}/cotisations-statut")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Statut des cotisations par membre pour la période de la session "
            + "(mois/annee optionnels : par défaut le mois de début de session)")
    public SessionCotisationsStatutResponse cotisationsStatut(
            @PathVariable UUID id,
            @RequestParam(required = false) Short mois,
            @RequestParam(required = false) Short annee) {
        return sessionService.cotisationsStatut(id, mois, annee);
    }

    @PostMapping("/{id}/valider-benefice/{ordreBeneficiaireId}")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Valider le benefice d'un membre dans la session")
    public SessionResponse validerBenefice(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId,
            @Valid @RequestBody ValiderBeneficeRequest request) {
        return sessionService.validerBenefice(id, ordreBeneficiaireId, request);
    }

    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.session(#id))")
    @GetMapping("/{id}/rapport-tour/{ordreBeneficiaireId}")
    @Operation(summary = "Rapport de tour : cotisations, fond, repas, sanctions et bilan du bénéficiaire")
    public RapportTourResponse getRapportTour(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId) {
        return sessionService.getRapportTour(id, ordreBeneficiaireId);
    }

    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @PostMapping("/{id}/rapport-tour/{ordreBeneficiaireId}/renvoyer")
    @Operation(summary = "Renvoyer par email le rapport d'un tour passé, recalculé (Secrétaire / Président)")
    public java.util.Map<String, Integer> renvoyerRapportTour(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId) {
        return java.util.Map.of("destinataires", sessionService.renvoyerRapportTour(id, ordreBeneficiaireId));
    }

    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.session(#id))")
    @GetMapping("/{id}/rapport-fin-session")
    @Operation(summary = "Rapport de fin de session : bilan financier complet + fiche par membre")
    public RapportFinSessionResponse getRapportFinSession(@PathVariable UUID id) {
        return sessionService.getRapportFinSession(id);
    }

    @GetMapping("/{id}/fonds-aide-mensuel")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Fonds d'aide collectés mois par mois depuis le début de la session (matrice membres × mois)")
    public FondsAideMensuelResponse getFondsAideMensuel(@PathVariable UUID id) {
        return sessionService.getFondsAideMensuel(id);
    }

    @GetMapping("/{id}/fonds-aide-mensuel/pdf")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Fonds d'aide collectés mois par mois au format PDF (paysage)")
    public ResponseEntity<byte[]> getFondsAideMensuelPdf(@PathVariable UUID id) {
        FondsAideMensuelResponse data = sessionService.getFondsAideMensuel(id);
        byte[] pdf = fondsAideMensuelPdfBuilder.build(data);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("fonds-aide-session-" + data.sessionNumero() + ".pdf").build());
        headers.setContentLength(pdf.length);
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.session(#id))")
    @GetMapping("/{id}/rapport-fin-session/pdf")
    @Operation(summary = "Rapport de fin de session au format PDF (prêt à partager)")
    public ResponseEntity<byte[]> getRapportFinSessionPdf(@PathVariable UUID id) {
        RapportFinSessionResponse rapport = sessionService.getRapportFinSession(id);
        byte[] pdf = rapportFinSessionPdfBuilder.build(rapport);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("rapport-fin-session-" + rapport.sessionNumero() + ".pdf").build());
        headers.setContentLength(pdf.length);
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    @PostMapping("/{id}/annuler-benefice/{ordreBeneficiaireId}")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Annuler la validation d'un tour (remet le membre comme non bénéficié pour correction)")
    public SessionResponse annulerBenefice(
            @PathVariable UUID id,
            @PathVariable UUID ordreBeneficiaireId) {
        return sessionService.annulerBenefice(id, ordreBeneficiaireId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Supprimer une session et ses données (ordre des bénéficiaires + cotisations des mois couverts) — table rase pour recommencer")
    public void supprimerSession(@PathVariable UUID id) {
        sessionService.supprimerSession(id);
    }

    @GetMapping("/{id}/membres-eligibles-retard")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Liste les membres actifs non inscrits dans la session avec le détail du rattrapage")
    public List<MembreEligibleRetardResponse> membresEligiblesRetard(@PathVariable UUID id) {
        return sessionService.membresEligiblesRetard(id);
    }

    @PostMapping("/{id}/inscrire-en-retard/{membreId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.session(#id))")
    @Operation(summary = "Inscrit un membre en retard : cotisations rétroactives + complément aux bénéficiaires passés + ajout au calendrier")
    public InscrireEnRetardResult inscrireEnRetard(
            @PathVariable UUID id,
            @PathVariable UUID membreId,
            @RequestBody(required = false) InscrireEnRetardRequest request) {
        return sessionService.inscrireEnRetard(id, membreId, request);
    }
}
