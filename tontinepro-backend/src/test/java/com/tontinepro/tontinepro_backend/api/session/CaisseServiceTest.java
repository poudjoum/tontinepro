package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.session.dto.JournalCaisseResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.JournalCaisseResponse.CaisseSeance;
import com.tontinepro.tontinepro_backend.domain.aide.ArriereMembre;
import com.tontinepro.tontinepro_backend.domain.aide.ArriereMembreRepository;
import com.tontinepro.tontinepro_backend.domain.aide.ContributionFondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.FondsAide;
import com.tontinepro.tontinepro_backend.domain.aide.FondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.MouvementFondsAide;
import com.tontinepro.tontinepro_backend.domain.aide.MouvementFondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.ReglementArriere;
import com.tontinepro.tontinepro_backend.domain.aide.ReglementArriereRepository;
import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.cotisation.CotisationRepository;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.pret.EcheancePretRepository;
import com.tontinepro.tontinepro_backend.domain.pret.PretRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaisseServiceTest {

    @Mock MembreRepository membreRepository;
    @Mock SessionTontineRepository sessionRepository;
    @Mock OrdreBeneficiaireRepository ordreRepository;
    @Mock PeriodiciteService periodiciteService;
    @Mock CotisationRepository cotisationRepository;
    @Mock ReglementSanctionRepository reglementSanctionRepository;
    @Mock FondsAideRepository fondsAideRepository;
    @Mock MouvementFondsAideRepository mouvementFondsAideRepository;
    @Mock ContributionFondsAideRepository contributionFondsAideRepository;
    @Mock PretRepository pretRepository;
    @Mock EcheancePretRepository echeancePretRepository;
    @Mock ArriereMembreRepository arriereMembreRepository;
    @Mock ReglementArriereRepository reglementArriereRepository;

    CaisseService service;
    Tontine tontine;
    SessionTontine session;
    Membre ali, rivier;
    FondsAide fonds;
    List<Cotisation> cotisations = new ArrayList<>();
    List<ReglementSanction> reglements = new ArrayList<>();
    List<MouvementFondsAide> mouvements = new ArrayList<>();

    static final LocalDate SEANCE_1 = LocalDate.of(2026, 2, 28);
    static final LocalDate SEANCE_2 = LocalDate.of(2026, 3, 28);

    @BeforeEach
    void setUp() {
        CotisationsAVenirService avenir = new CotisationsAVenirService(membreRepository, sessionRepository,
                ordreRepository, cotisationRepository, periodiciteService);
        service = new CaisseService(avenir, cotisationRepository, reglementSanctionRepository, fondsAideRepository,
                mouvementFondsAideRepository, contributionFondsAideRepository, pretRepository,
                echeancePretRepository, arriereMembreRepository, reglementArriereRepository);

        tontine = Tontine.builder().id(UUID.randomUUID()).nom("LFD").mode(Tontine.ModeTontine.CLASSIQUE).build();
        session = SessionTontine.builder().id(UUID.randomUUID()).tontine(tontine).numero(1)
                .dateDebut(LocalDate.of(2026, 1, 24)).statut(SessionTontine.Statut.EN_COURS)
                .soldeReporte(new BigDecimal("1525205")).build();
        ali = Membre.builder().id(UUID.randomUUID()).tontine(tontine).prenom("Ali").nom("A").build();
        rivier = Membre.builder().id(UUID.randomUUID()).tontine(tontine).prenom("Rivier").nom("Essa'a").build();
        fonds = FondsAide.builder().id(UUID.randomUUID()).tontine(tontine).build();

        when(ordreRepository.findAllBySessionIdOrderByOrdre(session.getId())).thenReturn(List.of(
                tour(1, ali, SEANCE_1), tour(2, rivier, SEANCE_2),
                tour(3, ali, LocalDate.of(2026, 4, 25))));   // séance future : hors journal
        when(cotisationRepository.findAllByTontineId(tontine.getId())).thenReturn(cotisations);
        when(reglementSanctionRepository.findAllBySanctionTontineId(tontine.getId())).thenReturn(reglements);
        when(fondsAideRepository.findByTontineId(tontine.getId())).thenReturn(Optional.of(fonds));
        when(mouvementFondsAideRepository.findAllByFondsAideIdOrderByCreatedAtDesc(fonds.getId())).thenReturn(mouvements);
        lenient().when(pretRepository.findAllByMembreTontineId(tontine.getId())).thenReturn(List.of());

        // Fond global déclaré 1 525 205, dont 64 000 dus par Rivier : net 1 461 205
        ArriereMembre arriere = ArriereMembre.builder().id(UUID.randomUUID()).tontine(tontine).membre(rivier)
                .libelle("Fond non versé").montant(new BigDecimal("64000"))
                .dateConstat(LocalDate.of(2026, 1, 24)).build();
        when(arriereMembreRepository.findAllByTontineIdOrderByDateConstatAscCreatedAtAsc(tontine.getId()))
                .thenReturn(List.of(arriere));
        when(reglementArriereRepository.findAllByArriereTontineId(tontine.getId())).thenReturn(List.of(
                ReglementArriere.builder().arriere(arriere).montant(new BigDecimal("14000"))
                        .dateReglement(LocalDate.of(2026, 3, 1)).build()));
    }

    @Test
    void fondGlobalSeanceParSeance() {
        cotisations.add(cotisation(ali, 2, "5000"));
        cotisations.add(cotisation(rivier, 2, "5000"));
        cotisations.add(cotisation(ali, 3, "5000"));
        cotisations.add(Cotisation.builder().membre(rivier).tontine(tontine).mois((short) 3).annee((short) 2026)
                .montant(new BigDecimal("50000")).montantFondAide(new BigDecimal("5000"))
                .statut(Cotisation.Statut.EN_ATTENTE).build());      // non payée : ignorée
        reglements.add(reglement("2000", SEANCE_1));                 // payée le jour de la séance
        reglements.add(reglement("1000", LocalDate.of(2026, 3, 10))); // payée entre deux séances
        reglements.add(reglement("500", LocalDate.of(2026, 4, 1)));   // après la dernière séance tenue
        mouvements.add(MouvementFondsAide.builder().fondsAide(fonds)
                .typeMouvement(MouvementFondsAide.TypeMouvement.DECAISSEMENT).montant(new BigDecimal("20000"))
                .createdAt(OffsetDateTime.of(2026, 3, 15, 10, 0, 0, 0, ZoneOffset.UTC)).build());

        JournalCaisseResponse j = service.journal(session, LocalDate.of(2026, 4, 5));

        assertThat(j.seances()).extracting(CaisseSeance::date).containsExactly(SEANCE_1, SEANCE_2);

        CaisseSeance s1 = j.seances().get(0);
        assertThat(s1.fondAvant()).isEqualByComparingTo("1525205");
        assertThat(s1.fondCollecte()).isEqualByComparingTo("10000");
        assertThat(s1.sanctionsPayees()).isEqualByComparingTo("2000");
        assertThat(s1.totalEntrees()).isEqualByComparingTo("12000");
        assertThat(s1.fondApres()).isEqualByComparingTo("1537205");
        assertThat(s1.arrieresRestants()).isEqualByComparingTo("64000");
        assertThat(s1.netEnCaisse()).isEqualByComparingTo("1473205");

        CaisseSeance s2 = j.seances().get(1);
        assertThat(s2.fondAvant()).isEqualByComparingTo("1537205");
        assertThat(s2.fondCollecte()).isEqualByComparingTo("5000");
        assertThat(s2.sanctionsPayees()).isEqualByComparingTo("1000");
        assertThat(s2.aidesVersees()).isEqualByComparingTo("20000");
        assertThat(s2.fondApres()).isEqualByComparingTo("1523205");
        assertThat(s2.arrieresRestants()).isEqualByComparingTo("50000");

        assertThat(j.depuisDerniereSeance()).isNotNull();
        assertThat(j.depuisDerniereSeance().sanctionsPayees()).isEqualByComparingTo("500");
        assertThat(j.fondCaisseGlobal()).isEqualByComparingTo("1523705");
        assertThat(j.netEnCaisse()).isEqualByComparingTo("1473705");
    }

    @Test
    void sansMouvementLeFondResteLeSoldeReporte() {
        JournalCaisseResponse j = service.journal(session, LocalDate.of(2026, 3, 1));

        assertThat(j.seances()).hasSize(1);
        assertThat(j.seances().get(0).fondApres()).isEqualByComparingTo("1525205");
        assertThat(j.depuisDerniereSeance()).isNull();
        assertThat(j.netEnCaisse()).isEqualByComparingTo("1475205");   // 64 000 − 14 000 réglés le 01/03
    }

    private OrdreBeneficiaire tour(int ordre, Membre m, LocalDate date) {
        return OrdreBeneficiaire.builder().id(UUID.randomUUID()).session(session).membre(m)
                .ordre(ordre).dateBenefice(date).build();
    }

    private Cotisation cotisation(Membre m, int mois, String fond) {
        return Cotisation.builder().id(UUID.randomUUID()).membre(m).tontine(tontine)
                .mois((short) mois).annee((short) 2026).montant(new BigDecimal("50000"))
                .montantFondAide(new BigDecimal(fond)).statut(Cotisation.Statut.PAYEE).build();
    }

    private ReglementSanction reglement(String montant, LocalDate date) {
        Sanction s = Sanction.builder().id(UUID.randomUUID()).membre(ali).tontine(tontine)
                .typeSanction(Sanction.TypeSanction.ABSENCE_REUNION).montant(new BigDecimal(montant)).build();
        return ReglementSanction.builder().id(UUID.randomUUID()).sanction(s)
                .montant(new BigDecimal(montant)).dateReglement(date).build();
    }
}
