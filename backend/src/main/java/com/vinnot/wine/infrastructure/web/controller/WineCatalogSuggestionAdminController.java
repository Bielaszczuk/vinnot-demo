package com.vinnot.wine.infrastructure.web.controller;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand.Decision;
import com.vinnot.wine.application.port.in.ListPendingWineCatalogSuggestionsUseCase;
import com.vinnot.wine.application.port.in.ReviewWineCatalogSuggestionUseCase;
import com.vinnot.wine.application.query.model.ListPendingWineCatalogSuggestionsQuery;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.infrastructure.web.request.ApproveWineCatalogSuggestionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/** Review of the grapes, regions and countries the AI proposes for wines that lack them (#563). */
@RestController
@RequestMapping("/admin/wine-catalog-suggestions")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
@Tag(name = "Admin - Wine Catalog Suggestions", description = "Review of AI-proposed catalog data")
@RequiredArgsConstructor
public class WineCatalogSuggestionAdminController {

    private final ListPendingWineCatalogSuggestionsUseCase listUseCase;
    private final ReviewWineCatalogSuggestionUseCase reviewUseCase;

    @GetMapping
    @Operation(summary = "List pending catalog suggestions, oldest first")
    public ResponseEntity<PageResult<WineCatalogSuggestionResponse>> listPending(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(listUseCase.execute(new ListPendingWineCatalogSuggestionsQuery(page, size)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a catalog suggestion and apply it to the wine")
    public ResponseEntity<WineCatalogSuggestionResponse> approve(
            @AuthenticationPrincipal String principal,
            @PathVariable UUID id,
            @RequestBody(required = false) ApproveWineCatalogSuggestionRequest request) {
        UUID catalogId = Objects.nonNull(request) ? request.catalogId() : null;
        return ResponseEntity.ok(reviewUseCase.execute(new ReviewWineCatalogSuggestionCommand(
                id, UUID.fromString(principal), Decision.APPROVE, catalogId)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a catalog suggestion")
    public ResponseEntity<WineCatalogSuggestionResponse> reject(
            @AuthenticationPrincipal String principal,
            @PathVariable UUID id) {
        return ResponseEntity.ok(reviewUseCase.execute(new ReviewWineCatalogSuggestionCommand(
                id, UUID.fromString(principal), Decision.REJECT, null)));
    }
}
