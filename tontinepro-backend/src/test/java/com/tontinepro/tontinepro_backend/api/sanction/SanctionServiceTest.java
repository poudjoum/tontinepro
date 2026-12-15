package com.tontinepro.tontinepro_backend.api.sanction;

import com.tontinepro.tontinepro_backend.api.notification.NotificationService;
import com.tontinepro.tontinepro_backend.api.sanction.dto.ReglerSanctionRequest;
import com.tontinepro.tontinepro_backend.api.sanction.dto.SanctionResponse;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;
import com.tontinepro.tontinepro_backend.domain.sanction.SanctionRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import com.tontinepro.tontinepro_backend.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SanctionServiceTest {

    @Mock SanctionRepository sanctionRepository;
    @Mock ReglementSanctionRepository reglementRepository;
    @Mock MembreRepository membreRepository;
    @Mock UserRepository userRepository;
    @Mock NotificationService notificationService;
    @InjectMocks SanctionService service;

    Sanction sanction;
    List<ReglementSanction> reglements = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Tontine tontine = Tontine.builder().id(UUID.randomUUID()).nom("LFD").build();
        Membre membre = Membre.builder().id(UUID.randomUUID()).tontine(tontine).prenom("Ali").nom("A").build();
        sanction = Sanction.builder().id(UUID.randomUUID()).membre(membre).tontine(tontine)
                .typeSanction(Sanction.TypeSanction.ABSENCE_REUNION).montant(new BigDecimal("5000")).build();

        when(sanctionRepository.findById(sanction.getId())).thenReturn(Optional.of(sanction));
        lenient().when(reglementRepository.findAllBySanctionIdOrderByDateReglementAscCreatedAtAsc(sanction.getId()))
                .thenAnswer(inv -> List.copyOf(reglements));
        lenient().when(reglementRepository.save(any())).thenAnswer(inv -> {
            ReglementSanction r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            reglements.add(r);
            return r;
        });
        lenient().when(sanctionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void reglementPartielPuisSolde() {
        SanctionResponse r1 = service.regler(sanction.getId(),
                new ReglerSanctionRequest(new BigDecimal("2000"), LocalDate.now().minusDays(3)), "sec@test");
        assertThat(r1.payee()).isFalse();
        assertThat(r1.montantPaye()).isEqualByComparingTo("2000");
        assertThat(r1.resteAPayer()).isEqualByComparingTo("3000");
        assertThat(reglements.get(0).getDateReglement()).isEqualTo(LocalDate.now().minusDays(3));

        SanctionResponse r2 = service.marquerPayee(sanction.getId(), "sec@test");
        assertThat(r2.payee()).isTrue();
        assertThat(r2.resteAPayer()).isEqualByComparingTo("0");
        assertThat(reglements.get(1).getMontant()).isEqualByComparingTo("3000");
        assertThat(reglements.get(1).getDateReglement()).isEqualTo(LocalDate.now());
    }

    @Test
    void refuseUnReglementSuperieurAuReste() {
        reglements.add(ReglementSanction.builder().sanction(sanction).montant(new BigDecimal("4000"))
                .dateReglement(LocalDate.now()).build());
        assertThatThrownBy(() -> service.regler(sanction.getId(),
                new ReglerSanctionRequest(new BigDecimal("1500"), null), "sec@test"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dépasse le reste à payer");
    }

    @Test
    void refuseUneDateFuture() {
        assertThatThrownBy(() -> service.regler(sanction.getId(),
                new ReglerSanctionRequest(new BigDecimal("1000"), LocalDate.now().plusDays(1)), "sec@test"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
