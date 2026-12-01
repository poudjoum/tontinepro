package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse.Echeance;
import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.cotisation.CotisationRepository;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaireRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CotisationsAVenirServiceTest {

    @Mock MembreRepository membreRepository;
    @Mock SessionTontineRepository sessionRepository;
    @Mock OrdreBeneficiaireRepository ordreRepository;
    @Mock CotisationRepository cotisationRepository;
    @Mock PeriodiciteService periodiciteService;

    CotisationsAVenirService service;

    Tontine tontine;
    SessionTontine session;
    List<OrdreBeneficiaire> ordres = new ArrayList<>();
    List<Cotisation> cotisations = new ArrayList<>();

    Membre moi, yannick, ludovic, nadine, georges, retire;

    @BeforeEach
    void setUp() {
        service = new CotisationsAVenirService(membreRepository, sessionRepository,
                ordreRepository, cotisationRepository, periodiciteService);

        tontine = Tontine.builder().id(UUID.randomUUID()).nom("SIM").mode(Tontine.ModeTontine.CLASSIQUE).build();
        session = SessionTontine.builder().id(UUID.randomUUID()).tontine(tontine).numero(1)
                .dateDebut(LocalDate.of(2026, 5, 27)).build();

        georges = membre("Georges", "Essome");
        moi     = membre("Rodrigue", "Poudjoum");
        yannick = membre("Yannick", "Mouafo");
        ludovic = membre("Ludovic", "Tematio");
        nadine  = membre("Nadine", "Sikadih");
        retire  = membre("Parti", "Avant");
        retire.setStatut(Membre.Statut.RETIRE);

        // Calendrier (ordres volontairement dans le désordre par rapport aux dates)
        tour(12, georges, LocalDate.of(2026, 5, 30), true);
        tour(6,  moi,     LocalDate.of(2026, 11, 28), true);
        tour(24, yannick, LocalDate.of(2026, 12, 26), false);
        tour(20, retire,  LocalDate.of(2026, 12, 26), false);
        tour(17, ludovic, LocalDate.of(2027, 1, 30), false);
        tour(21, nadine,  LocalDate.of(2027, 5, 29), false);

        // Ce que chacun m'a versé à mon tour (novembre)
        cotisation(yannick, 11, 2026, "50000", Cotisation.Statut.PAYEE);
        cotisation(ludovic, 11, 2026, "30000", Cotisation.Statut.PAYEE);
        cotisation(nadine,  11, 2026, "0",     Cotisation.Statut.PAYEE);
        // J'ai déjà payé décembre
        cotisation(moi,     12, 2026, "50000", Cotisation.Statut.PAYEE);

        when(membreRepository.profil("moi@test", tontine.getId())).thenReturn(Optional.of(moi));
        lenient().when(sessionRepository.findTopByTontineIdOrderByNumeroDesc(tontine.getId()))
                .thenReturn(Optional.of(session));
        lenient().when(ordreRepository.findAllBySessionIdOrderByOrdre(session.getId())).thenReturn(ordres);
        lenient().when(cotisationRepository.findAllByTontineIdAndMoisAndAnnee(eq(tontine.getId()), anyShort(), anyShort()))
                .thenAnswer(inv -> {
                    short mois = inv.getArgument(1), annee = inv.getArgument(2);
                    return cotisations.stream()
                            .filter(c -> c.getMois() == mois && c.getAnnee() == annee).toList();
                });
    }

    @Test
    void chaqueBeneficiaireSuivantRecoitCeQuIlMAVerse() {
        MesCotisationsAVenirResponse r = service.mesCotisationsAVenir("moi@test", tontine.getId());

        assertThat(r.applicable()).isTrue();
        assertThat(r.aBeneficie()).isTrue();
        assertThat(r.dateMonTour()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(r.echeances()).extracting(Echeance::beneficiaire)
                .containsExactly("Yannick Mouafo", "Ludovic Tematio", "Nadine Sikadih");
        assertThat(r.echeances()).extracting(e -> e.montant().intValue())
                .containsExactly(50000, 30000, 0);
        assertThat(r.echeances()).extracting(Echeance::payee).containsExactly(true, false, false);
        // Décembre déjà payé : il reste Ludovic (30 000) + Nadine (0)
        assertThat(r.totalRestant()).isEqualByComparingTo("30000");
    }

    @Test
    void unBeneficiaireQuiNAPasPayeAMonTourDonneZero() {
        cotisations.removeIf(c -> c.getMembre() == ludovic);
        cotisation(ludovic, 11, 2026, "30000", Cotisation.Statut.EN_RETARD);

        MesCotisationsAVenirResponse r = service.mesCotisationsAVenir("moi@test", tontine.getId());

        assertThat(r.echeances().get(1).montant()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void avantSonTourLEcheancierEstVide() {
        ordres.stream().filter(o -> o.getMembre() == moi).forEach(o -> o.setBeneficie(false));

        MesCotisationsAVenirResponse r = service.mesCotisationsAVenir("moi@test", tontine.getId());

        assertThat(r.aBeneficie()).isFalse();
        assertThat(r.dateMonTour()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(r.echeances()).isEmpty();
    }

    @Test
    void tontineALotNonConcernee() {
        tontine.setMode(Tontine.ModeTontine.A_LOT);

        MesCotisationsAVenirResponse r = service.mesCotisationsAVenir("moi@test", tontine.getId());

        assertThat(r.applicable()).isFalse();
        assertThat(r.echeances()).isEmpty();
    }

    @Test
    void dateManquanteCalculeeSelonLaPeriodicite() {
        OrdreBeneficiaire nadineTour = ordres.get(ordres.size() - 1);
        nadineTour.setDateBenefice(null);
        List<LocalDate> calculees = new ArrayList<>();
        for (int i = 0; i < ordres.size(); i++) calculees.add(LocalDate.of(2027, 6, 26));
        when(periodiciteService.calculerDatesBenefice(any(), any(), eq(ordres.size()))).thenReturn(calculees);

        MesCotisationsAVenirResponse r = service.mesCotisationsAVenir("moi@test", tontine.getId());

        assertThat(r.echeances().get(2).dateTour()).isEqualTo(LocalDate.of(2027, 6, 26));
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private Membre membre(String prenom, String nom) {
        return Membre.builder().id(UUID.randomUUID()).tontine(tontine).prenom(prenom).nom(nom)
                .statut(Membre.Statut.ACTIF).build();
    }

    private void tour(int ordre, Membre m, LocalDate date, boolean beneficie) {
        ordres.add(OrdreBeneficiaire.builder().id(UUID.randomUUID()).session(session).membre(m)
                .ordre(ordre).dateBenefice(date).beneficie(beneficie).build());
    }

    private void cotisation(Membre m, int mois, int annee, String montant, Cotisation.Statut statut) {
        cotisations.add(Cotisation.builder().id(UUID.randomUUID()).membre(m).tontine(tontine)
                .mois((short) mois).annee((short) annee).montant(new BigDecimal(montant))
                .statut(statut).build());
    }
}
