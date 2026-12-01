package com.tontinepro.tontinepro_backend.domain.compterendu;

import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import com.tontinepro.tontinepro_backend.domain.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Compte rendu rédigé d'une séance (déroulement, décisions, divers).
 * Version courante ; chaque version enregistrée est aussi conservée dans
 * {@link CompteRenduSeanceVersion}.
 */
@Entity
@Table(name = "comptes_rendus_seance",
       uniqueConstraints = @UniqueConstraint(name = "uq_compte_rendu_seance",
                                             columnNames = {"tontine_id", "date_seance"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompteRenduSeance {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tontine_id", nullable = false)
    private Tontine tontine;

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

    @Column(nullable = false)
    @Builder.Default
    private int version = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modifie_par_id")
    private User modifiePar;

    /** Nom affiché de l'auteur, figé au moment de l'enregistrement. */
    @Column(name = "modifie_par_nom", length = 255)
    private String modifieParNom;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
