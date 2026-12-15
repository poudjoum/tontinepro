package com.tontinepro.tontinepro_backend.api.sanction;

import com.tontinepro.tontinepro_backend.api.sanction.dto.CreerSanctionRequest;
import com.tontinepro.tontinepro_backend.api.sanction.dto.ReglerSanctionRequest;
import com.tontinepro.tontinepro_backend.api.sanction.dto.SanctionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sanctions")
@RequiredArgsConstructor
@Tag(name = "Sanctions")
public class SanctionController {

    private final SanctionService sanctionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gereOuCenseur(authentication.name, @tontineDe.membre(#request.membreId()))")
    @Operation(summary = "Créer une sanction (Censeur / Secrétaire / Président)")
    public SanctionResponse creer(@Valid @RequestBody CreerSanctionRequest request) {
        return sanctionService.creer(request);
    }

    @GetMapping
    @PreAuthorize("@sec.gereOuCenseur(authentication.name, #tontineId)")
    @Operation(summary = "Lister les sanctions d'une tontine")
    public List<SanctionResponse> lister(
            @RequestParam UUID tontineId,
            @RequestParam(required = false) Boolean payee
    ) {
        return sanctionService.listerParTontine(tontineId, payee);
    }

    @GetMapping("/mes-sanctions")
    @Operation(summary = "Mes sanctions")
    public List<SanctionResponse> mesSanctions(@AuthenticationPrincipal UserDetails principal,
                                               @RequestParam(required = false) UUID tontineId) {
        return sanctionService.mesSanctions(principal.getUsername(), tontineId);
    }

    @PatchMapping("/{id}/payer")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.sanction(#id))")
    @Operation(summary = "Marquer une sanction comme payée (Secrétaire / Président)")
    public SanctionResponse marquerPayee(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return sanctionService.marquerPayee(id, principal.getUsername());
    }

    @PostMapping("/{id}/reglements")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.sanction(#id))")
    @Operation(summary = "Encaisser un règlement partiel ou total d'une sanction (Secrétaire / Président)")
    public SanctionResponse regler(
            @PathVariable UUID id,
            @Valid @RequestBody ReglerSanctionRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return sanctionService.regler(id, request, principal.getUsername());
    }

    @DeleteMapping("/{id}/reglements/{reglementId}")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.sanction(#id))")
    @Operation(summary = "Annuler un règlement de sanction saisi par erreur (Secrétaire / Président)")
    public SanctionResponse annulerReglement(@PathVariable UUID id, @PathVariable UUID reglementId) {
        return sanctionService.annulerReglement(id, reglementId);
    }
}
