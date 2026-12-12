package com.vinnot.legal.infrastructure.web;

import com.vinnot.legal.domain.model.TermsSelection;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AcceptanceRequest(
        @NotBlank @Size(max = 40) String version,
        // es or en; any other value reaches LegalAgreementService, which answers 422 LEGAL_LOCALE_INVALID.
        @NotNull @Size(max = 35) String locale,
        @Pattern(regexp = "[a-f0-9]{64}") @NotNull String contentHash,
        @AssertTrue boolean accepted) {
    public TermsSelection selection() {
        return new TermsSelection(version, locale, contentHash, accepted);
    }
}
