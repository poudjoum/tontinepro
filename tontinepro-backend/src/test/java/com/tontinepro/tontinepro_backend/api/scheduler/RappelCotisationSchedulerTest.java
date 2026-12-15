package com.tontinepro.tontinepro_backend.api.scheduler;

import com.tontinepro.tontinepro_backend.api.notification.NotificationService;
import com.tontinepro.tontinepro_backend.api.session.CotisationsAVenirService;
import com.tontinepro.tontinepro_backend.api.session.PeriodiciteService;
import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.cotisation.CotisationRepository;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.notification.Notification;
import com.tontinepro.tontinepro_backend.domain.notification.NotificationRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;
import com.tontinepro.tontinepro_backend.domain.sanction.SanctionRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaireRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import com.tontinepro.tontinepro_backend.domain.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RappelCotisationSchedulerTest {

    @Mock MembreRepository membreRepository;
    @Mock SessionTontineRepository sessionRepository;
    @Mock OrdreBeneficiaireRepository ordreRepository;
    @Mock CotisationRepository cotisationRepository;
    @Mock PeriodiciteService periodiciteService;
    @Mock NotificationService notificationService;
    @Mock NotificationRepository notificationRepository;
    @Mock SanctionRepository sanctionRepository;
    @Mock ReglementSanctionRepository reglementSanctionRepository;

    RappelCotisationScheduler scheduler;
    Tontine tontine;
    SessionTontine session;
    List<OrdreBeneficiaire> ordres = new ArrayList<>();
    List<Cotisation> cotisations = new ArrayList<>();
    List<Sanction> sanctions = new ArrayList<>();
    List<ReglementSanction> reglements = new ArrayList<>();
    List<Membre> actifs = new ArrayList<>();
    Membre moi, yannick, ange;

    @BeforeEach
    void setUp() {
        CotisationsAVenirService service = new CotisationsAVenirService(membreRepository, sessionRepository,
                ordreRepository, cotisationRepository, periodiciteService);
        scheduler = new RappelCotisationScheduler(sessionRepository, service, notificationService, notificationRepository,
                membreRepository, sanctionRepository, reglementSanctionRepository);
        ReflectionTestUtils.setField(scheduler, "joursAvant", 3);
        ReflectionTestUtils.setField(scheduler, "frontendUrl", "https://tontinepro.test");

        tontine = Tontine.builder().id(UUID.randomUUID()).nom("SIM")
                .mode(Tontine.ModeTontine.CLASSIQUE).actif(true).build();
        session = SessionTontine.builder().id(UUID.randomUUID()).tontine(tontine).numero(1)
                .dateDebut(LocalDate.of(2026, 5, 27)).statut(SessionTontine.Statut.EN_COURS).build();
        moi = membre("Rodrigue", "Poudjoum");
        yannick = membre("Yannick", "Mouafo");
        ange = membre("Ange", "Kamga");
        actifs.addAll(List.of(moi, yannick));

        ordres.add(tour(6, moi, LocalDate.of(2026, 11, 28), true));
        ordres.add(tour(24, yannick, LocalDate.of(2026, 12, 26), false));
        cotisations.add(cotisation(yannick, 11, "50000", Cotisation.Statut.PAYEE));

        when(sessionRepository.findAllByStatut(SessionTontine.Statut.EN_COURS)).thenReturn(List.of(session));
        lenient().when(membreRepository.findAllByTontineIdAndStatut(tontine.getId(), Membre.Statut.ACTIF))
                .thenReturn(actifs);
        lenient().when(sanctionRepository.findAllByTontineId(tontine.getId())).thenReturn(sanctions);
        lenient().when(reglementSanctionRepository.findAllBySanctionTontineId(tontine.getId())).thenReturn(reglements);
        lenient().when(ordreRepository.findAllBySessionIdOrderByOrdre(session.getId())).thenReturn(ordres);
        lenient().when(cotisationRepository.findAllByTontineIdAndMoisAndAnnee(eq(tontine.getId()), anyShort(), anyShort()))
                .thenAnswer(inv -> {
                    short mois = inv.getArgument(1);
                    return cotisations.stream().filter(c -> c.getMois() == mois).toList();
                });
    }

    @Test
    void rappelTroisJoursAvantLeTour() {
        int envoyes = scheduler.envoyerRappels(LocalDate.of(2026, 12, 23));

        assertThat(envoyes).isEqualTo(1);
        ArgumentCaptor<String> corps = ArgumentCaptor.forClass(String.class);
        verify(notificationService).notifier(eq(moi.getUser()), eq(Notification.Type.COTISATION_RAPPEL),
                anyString(), anyString(), anyString(), corps.capture(),
                eq(ordres.get(1).getId()), eq("ORDRE_BENEFICIAIRE"));
        assertThat(corps.getValue())
                .contains("Bénéficiaire : Yannick Mouafo")
                .contains("Montant à cotiser : 50 000 FCFA")
                .contains("samedi 26 décembre 2026")
                .contains("https://tontinepro.test/mon-tour");
    }

    @Test
    void pasDeRappelUnAutreJour() {
        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 22))).isZero();
        verify(notificationService, never()).notifier(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void pasDeRappelSiDejaPayeOuDejaEnvoye() {
        cotisations.add(cotisation(moi, 12, "50000", Cotisation.Statut.PAYEE));
        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isZero();

        cotisations.removeIf(c -> c.getMembre() == moi);
        when(notificationRepository.existsByUserIdAndTypeAndReferenceId(
                moi.getUser().getId(), Notification.Type.COTISATION_RAPPEL, ordres.get(1).getId())).thenReturn(true);
        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isZero();
    }

    @Test
    void pasDeRappelQuandLeMontantEstZero() {
        cotisations.clear();
        cotisations.add(cotisation(yannick, 11, "0", Cotisation.Statut.PAYEE));
        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isZero();
    }

    @Test
    void rappelSansMontantAvantSonTourEtSanctionsRestantes() {
        // Ange n'a pas encore reçu son tour : la tontine n'a pas de montant ; 2 000 sur 5 000 déjà réglés
        ordres.add(tour(30, ange, LocalDate.of(2027, 1, 30), false));
        actifs.add(ange);
        Sanction absence = sanction(ange, "5000", "Absence non justifiée à la réunion du 2026-11-28");
        sanctions.add(absence);
        reglements.add(ReglementSanction.builder().id(UUID.randomUUID()).sanction(absence)
                .montant(new BigDecimal("2000")).dateReglement(LocalDate.of(2026, 11, 28)).build());

        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isEqualTo(2);

        ArgumentCaptor<String> corps = ArgumentCaptor.forClass(String.class);
        verify(notificationService).notifier(eq(ange.getUser()), eq(Notification.Type.COTISATION_RAPPEL),
                anyString(), anyString(), anyString(), corps.capture(),
                eq(ordres.get(1).getId()), eq("ORDRE_BENEFICIAIRE"));
        assertThat(corps.getValue())
                .contains("pas de montant fixé")
                .contains("Sanctions à payer : 3 000 FCFA")
                .contains("Absence non justifiée à la réunion du 2026-11-28 : 3 000 FCFA");
    }

    @Test
    void rappelDesSanctionsMemeQuandLaCotisationEstPayee() {
        cotisations.add(cotisation(moi, 12, "50000", Cotisation.Statut.PAYEE));
        sanctions.add(sanction(moi, "2000", null));

        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isEqualTo(1);

        ArgumentCaptor<String> corps = ArgumentCaptor.forClass(String.class);
        verify(notificationService).notifier(eq(moi.getUser()), eq(Notification.Type.COTISATION_RAPPEL),
                anyString(), anyString(), anyString(), corps.capture(), any(), any());
        assertThat(corps.getValue())
                .doesNotContain("Montant à cotiser")
                .contains("Sanctions à payer : 2 000 FCFA");
    }

    @Test
    void pasDeRappelPourUneSanctionEntierementReglee() {
        cotisations.add(cotisation(moi, 12, "50000", Cotisation.Statut.PAYEE));
        Sanction s = sanction(moi, "2000", null);
        sanctions.add(s);
        reglements.add(ReglementSanction.builder().id(UUID.randomUUID()).sanction(s)
                .montant(new BigDecimal("2000")).dateReglement(LocalDate.of(2026, 12, 1)).build());

        assertThat(scheduler.envoyerRappels(LocalDate.of(2026, 12, 23))).isZero();
    }

    private Sanction sanction(Membre m, String montant, String motif) {
        return Sanction.builder().id(UUID.randomUUID()).membre(m).tontine(tontine)
                .typeSanction(Sanction.TypeSanction.ABSENCE_REUNION).montant(new BigDecimal(montant))
                .motif(motif).createdAt(OffsetDateTime.now()).build();
    }

    private Membre membre(String prenom, String nom) {
        User u = User.builder().id(UUID.randomUUID()).email(prenom.toLowerCase() + "@test").build();
        return Membre.builder().id(UUID.randomUUID()).user(u).tontine(tontine).prenom(prenom).nom(nom)
                .statut(Membre.Statut.ACTIF).build();
    }

    private OrdreBeneficiaire tour(int ordre, Membre m, LocalDate date, boolean beneficie) {
        return OrdreBeneficiaire.builder().id(UUID.randomUUID()).session(session).membre(m)
                .ordre(ordre).dateBenefice(date).beneficie(beneficie).build();
    }

    private Cotisation cotisation(Membre m, int mois, String montant, Cotisation.Statut statut) {
        return Cotisation.builder().id(UUID.randomUUID()).membre(m).tontine(tontine)
                .mois((short) mois).annee((short) 2026).montant(new BigDecimal(montant)).statut(statut).build();
    }
}
