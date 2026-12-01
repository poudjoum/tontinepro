package com.tontinepro.tontinepro_backend.api.compterendu;

import com.tontinepro.tontinepro_backend.api.compterendu.dto.*;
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
@RequestMapping("/api/v1/comptes-rendus")
@RequiredArgsConstructor
@Tag(name = "Comptes rendus de séance")
public class CompteRenduController {

    private final CompteRenduService service;

    @GetMapping
    @PreAuthorize("@sec.membreOuGere(authentication.name, #tontineId)")
    @Operation(summary = "Archive des comptes rendus de séance d'une tontine, du plus récent au plus ancien")
    public List<CompteRenduResume> lister(@RequestParam UUID tontineId) {
        return service.lister(tontineId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.compteRendu(#id))")
    @Operation(summary = "Version courante d'un compte rendu, avec le lien vers le rapport de tour du même jour")
    public CompteRenduResponse detail(@PathVariable UUID id) {
        return service.detail(id);
    }

    @GetMapping("/{id}/versions")
    @PreAuthorize("@sec.membreOuGere(authentication.name, @tontineDe.compteRendu(#id))")
    @Operation(summary = "Toutes les versions enregistrées d'un compte rendu, de la plus récente à la plus ancienne")
    public List<CompteRenduVersionResponse> versions(@PathVariable UUID id) {
        return service.versions(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@sec.gere(authentication.name, #request.tontineId())")
    @Operation(summary = "Rédiger le compte rendu d'une séance (président ou secrétaire)")
    public CompteRenduResponse creer(@Valid @RequestBody CreerCompteRenduRequest request,
                                     @AuthenticationPrincipal UserDetails principal) {
        return service.creer(request, principal.getUsername());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@sec.gere(authentication.name, @tontineDe.compteRendu(#id))")
    @Operation(summary = "Modifier un compte rendu : crée une nouvelle version. "
            + "409 si quelqu'un a enregistré depuis la version attendue.")
    public CompteRenduResponse modifier(@PathVariable UUID id,
                                        @Valid @RequestBody ModifierCompteRenduRequest request,
                                        @AuthenticationPrincipal UserDetails principal) {
        return service.modifier(id, request, principal.getUsername());
    }
}
