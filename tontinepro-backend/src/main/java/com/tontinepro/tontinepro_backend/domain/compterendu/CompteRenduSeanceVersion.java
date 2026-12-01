package com.tontinepro.tontinepro_backend.domain.compterendu;

import com.tontinepro.tontinepro_backend.domain.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Copie figée d'un compte rendu tel qu'il était à une version donnée. */
@Entity
@Table(name = "comptes_rendus_seance_versions",
       uniqueConstraints = @UniqueConstraint(name = "uq_compte_rendu_version",
                                             columnNames = {"compte_rendu_id", "version"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompteRenduSeanceVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compte_rendu_id", nullable = false)
    private CompteRenduSeance compteRendu;

    @Column(nullable = false)
    private int version;

    @Column(name = "date_seance", nullable = false)
    private LocalDate dateSeance;

    @Column(length = 200)
    private String lieu;

    @Column(name = "nombre_presents")
    private Integer nombrePresents;

    @Column(columnDefinition = "TEXT")
    private String deroulement;

    @Column(columnDefinition = "TEXT")
    private String decisions;

    @Column(columnDefinition = "TEXT")
    private String divers;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modifie_par_id")
    private User modifiePar;

    @Column(name = "modifie_par_nom", length = 255)
    private String modifieParNom;

    @Column(name = "modifie_le", nullable = false)
    @Builder.Default
    private OffsetDateTime modifieLe = OffsetDateTime.now();

    /** Fige l'état courant du compte rendu. */
    public static CompteRenduSeanceVersion de(CompteRenduSeance cr) {
        return CompteRenduSeanceVersion.builder()
                .compteRendu(cr)
                .version(cr.getVersion())
                .dateSeance(cr.getDateSeance())
                .lieu(cr.getLieu())
                .nombrePresents(cr.getNombrePresents())
                .deroulement(cr.getDeroulement())
                .decisions(cr.getDecisions())
                .divers(cr.getDivers())
                .modifiePar(cr.getModifiePar())
                .modifieParNom(cr.getModifieParNom())
                .build();
    }
}
