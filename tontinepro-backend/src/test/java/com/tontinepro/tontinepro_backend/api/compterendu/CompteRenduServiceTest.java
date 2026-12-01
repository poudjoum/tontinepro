package com.tontinepro.tontinepro_backend.api.compterendu;

import com.tontinepro.tontinepro_backend.api.compterendu.dto.*;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeance;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceRepository;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceVersion;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceVersionRepository;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaireRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import com.tontinepro.tontinepro_backend.domain.tontine.TontineRepository;
import com.tontinepro.tontinepro_backend.domain.user.User;
import com.tontinepro.tontinepro_backend.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompteRenduServiceTest {

    @Mock CompteRenduSeanceRepository compteRenduRepository;
    @Mock CompteRenduSeanceVersionRepository versionRepository;
    @Mock TontineRepository tontineRepository;
    @Mock MembreRepository membreRepository;
    @Mock UserRepository userRepository;
    @Mock SessionTontineRepository sessionRepository;
    @Mock OrdreBeneficiaireRepository ordreRepository;

    CompteRenduService service;
    Tontine tontine;
    User secretaire;
    static final LocalDate SEANCE = LocalDate.of(2026, 11, 28);

    @BeforeEach
    void setUp() {
        service = new CompteRenduService(compteRenduRepository, versionRepository, tontineRepository,
                membreRepository, userRepository, sessionRepository, ordreRepository);
        tontine = Tontine.builder().id(UUID.randomUUID()).nom("SIM").build();
        secretaire = User.builder().id(UUID.randomUUID()).email("sec@test").build();

        lenient().when(userRepository.findByEmail("sec@test")).thenReturn(Optional.of(secretaire));
        lenient().when(membreRepository.profil("sec@test", tontine.getId())).thenReturn(Optional.of(
                Membre.builder().prenom("Carolle ").nom("Watat").build()));
        lenient().when(compteRenduRepository.save(any())).thenAnswer(inv -> {
            CompteRenduSeance cr = inv.getArgument(0);
            if (cr.getId() == null) cr.setId(UUID.randomUUID());
            return cr;
        });
        lenient().when(sessionRepository.findAllByTontineIdOrderByNumeroDesc(tontine.getId())).thenReturn(List.of());
    }

    @Test
    void creerEnregistreLaVersion1SigneeParLAuteur() {
        when(tontineRepository.findById(tontine.getId())).thenReturn(Optional.of(tontine));

        CompteRenduResponse r = service.creer(new CreerCompteRenduRequest(tontine.getId(),
                contenu("  Chez Carolle  ", "Ouverture à 15h", "   ")), "sec@test");

        assertThat(r.version()).isEqualTo(1);
        assertThat(r.lieu()).isEqualTo("Chez Carolle");
        assertThat(r.decisions()).isNull();
        assertThat(r.modifiePar()).isEqualTo("Carolle Watat");
        ArgumentCaptor<CompteRenduSeanceVersion> v = ArgumentCaptor.forClass(CompteRenduSeanceVersion.class);
        verify(versionRepository).save(v.capture());
        assertThat(v.getValue().getVersion()).isEqualTo(1);
        assertThat(v.getValue().getDeroulement()).isEqualTo("Ouverture à 15h");
    }

    @Test
    void unSeulCompteRenduParSeance() {
        when(tontineRepository.findById(tontine.getId())).thenReturn(Optional.of(tontine));
        when(compteRenduRepository.existsByTontineIdAndDateSeance(tontine.getId(), SEANCE)).thenReturn(true);

        assertThatThrownBy(() -> service.creer(new CreerCompteRenduRequest(tontine.getId(),
                contenu("Lieu", "x", null)), "sec@test"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("28/11/2026");
        verify(compteRenduRepository, never()).save(any());
    }

    @Test
    void modifierCreeUneNouvelleVersionEtGardeLAncienne() {
        CompteRenduSeance cr = existant(2);

        CompteRenduResponse r = service.modifier(cr.getId(),
                new ModifierCompteRenduRequest(2, contenu("Lieu", "Déroulement corrigé", "Décision")), "sec@test");

        assertThat(r.version()).isEqualTo(3);
        assertThat(r.deroulement()).isEqualTo("Déroulement corrigé");
        ArgumentCaptor<CompteRenduSeanceVersion> v = ArgumentCaptor.forClass(CompteRenduSeanceVersion.class);
        verify(versionRepository).save(v.capture());
        assertThat(v.getValue().getVersion()).isEqualTo(3);
    }

    @Test
    void enregistrerSansChangementNeCreePasDeVersion() {
        CompteRenduSeance cr = existant(2);

        CompteRenduResponse r = service.modifier(cr.getId(),
                new ModifierCompteRenduRequest(2, contenu("Lieu ", "Déroulement", "")), "sec@test");

        assertThat(r.version()).isEqualTo(2);
        verify(versionRepository, never()).save(any());
        verify(compteRenduRepository, never()).save(any());
    }

    @Test
    void conflitSiQuelquUnAEnregistreEntreTemps() {
        CompteRenduSeance cr = existant(3);
        cr.setModifieParNom("Rodrigue Poudjoum");

        assertThatThrownBy(() -> service.modifier(cr.getId(),
                new ModifierCompteRenduRequest(2, contenu("Lieu", "Mon texte", null)), "sec@test"))
                .isInstanceOf(ConflitVersionException.class)
                .hasMessageContaining("Rodrigue Poudjoum");
        verify(versionRepository, never()).save(any());
    }

    @Test
    void lienVersLeRapportDeTourDuMemeJour() {
        CompteRenduSeance cr = existant(1);
        SessionTontine session = SessionTontine.builder().id(UUID.randomUUID()).tontine(tontine)
                .dateDebut(LocalDate.of(2026, 5, 27)).build();
        OrdreBeneficiaire retire = OrdreBeneficiaire.builder().id(UUID.randomUUID()).dateBenefice(SEANCE).beneficie(false).build();
        OrdreBeneficiaire paye = OrdreBeneficiaire.builder().id(UUID.randomUUID()).dateBenefice(SEANCE).beneficie(true).build();
        when(sessionRepository.findAllByTontineIdOrderByNumeroDesc(tontine.getId())).thenReturn(List.of(session));
        when(ordreRepository.findAllBySessionIdOrderByOrdre(session.getId())).thenReturn(List.of(retire, paye));

        CompteRenduResponse r = service.detail(cr.getId());

        assertThat(r.sessionId()).isEqualTo(session.getId());
        assertThat(r.ordreBeneficiaireId()).isEqualTo(paye.getId());
    }

    private CompteRenduSeance existant(int version) {
        CompteRenduSeance cr = CompteRenduSeance.builder().id(UUID.randomUUID()).tontine(tontine)
                .dateSeance(SEANCE).lieu("Lieu").deroulement("Déroulement").version(version).build();
        when(compteRenduRepository.findById(cr.getId())).thenReturn(Optional.of(cr));
        return cr;
    }

    private static CompteRenduContenu contenu(String lieu, String deroulement, String decisions) {
        return new CompteRenduContenu(SEANCE, lieu, null, deroulement, decisions, null);
    }
}
