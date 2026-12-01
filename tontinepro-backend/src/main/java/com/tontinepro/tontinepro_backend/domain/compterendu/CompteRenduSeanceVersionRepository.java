package com.tontinepro.tontinepro_backend.domain.compterendu;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CompteRenduSeanceVersionRepository extends JpaRepository<CompteRenduSeanceVersion, UUID> {

    List<CompteRenduSeanceVersion> findAllByCompteRenduIdOrderByVersionDesc(UUID compteRenduId);
}
