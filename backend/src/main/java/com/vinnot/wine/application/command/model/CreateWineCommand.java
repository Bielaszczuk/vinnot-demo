package com.vinnot.wine.application.command.model;

import com.vinnot.shared.application.command.Command;
import com.vinnot.wine.domain.valueobject.GrapeComposition;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Command to create a new wine.
 *
 * @param name           the wine name
 * @param wineryId       the winery ID
 * @param wineType       the wine type
 * @param vintage        the vintage year
 * @param style          the wine style
 * @param grapes         the grape varieties
 * @param allergens      the allergens
 * @param descriptionEs  Spanish description
 * @param descriptionEn  English description
 * @param alcoholContent alcohol percentage
 * @param servingTempMin minimum serving temperature
 * @param servingTempMax maximum serving temperature
 * @param priceMin       minimum price
 * @param priceMax       maximum price
 * @param imageUrl       the image URL
 * @param isFeatured     whether featured
 * @param createdBy      the creating user ID
 * @param grapeComposition          each grape with its share; when present it also sets the grapes (#568)
 * @param vineyardAltitudeMinMeters lowest altitude of the wine's own vineyards, in meters
 * @param vineyardAltitudeMaxMeters highest altitude of the wine's own vineyards, in meters
 */
public record CreateWineCommand(
        String name,
        UUID wineryId,
        String wineType,
        Integer vintage,
        String style,
        List<String> grapes,
        List<String> allergens,
        String descriptionEs,
        String descriptionEn,
        BigDecimal alcoholContent,
        Integer servingTempMin,
        Integer servingTempMax,
        BigDecimal priceMin,
        BigDecimal priceMax,
        String imageUrl,
        boolean isFeatured,
        UUID createdBy,
        Boolean isActive,
        Integer acidityScore,
        Integer tanninScore,
        Integer bodyScore,
        Integer sweetnessScore,
        List<GrapeComposition.Share> grapeComposition,
        Integer vineyardAltitudeMinMeters,
        Integer vineyardAltitudeMaxMeters
) implements Command<UUID> {
    /** A command without grape shares or vineyard altitude. */
    public CreateWineCommand(String name, UUID wineryId, String wineType, Integer vintage, String style,
            List<String> grapes, List<String> allergens, String descriptionEs, String descriptionEn,
            BigDecimal alcoholContent, Integer servingTempMin, Integer servingTempMax, BigDecimal priceMin,
            BigDecimal priceMax, String imageUrl, boolean isFeatured, UUID createdBy, Boolean isActive,
            Integer acidityScore, Integer tanninScore, Integer bodyScore, Integer sweetnessScore) {
        this(name, wineryId, wineType, vintage, style, grapes, allergens, descriptionEs, descriptionEn,
                alcoholContent, servingTempMin, servingTempMax, priceMin, priceMax, imageUrl, isFeatured, createdBy,
                isActive, acidityScore, tanninScore, bodyScore, sweetnessScore, null, null, null);
    }

    public CreateWineCommand(
            String name,
            UUID wineryId,
            String wineType,
            Integer vintage,
            String style,
            List<String> grapes,
            List<String> allergens,
            String descriptionEs,
            String descriptionEn,
            BigDecimal alcoholContent,
            Integer servingTempMin,
            Integer servingTempMax,
            BigDecimal priceMin,
            BigDecimal priceMax,
            String imageUrl,
            boolean isFeatured,
            UUID createdBy
    ) {
        this(name, wineryId, wineType, vintage, style, grapes, allergens, descriptionEs,
                descriptionEn, alcoholContent, servingTempMin, servingTempMax, priceMin, priceMax, imageUrl, isFeatured, createdBy,
                null, null, null, null, null);
    }
}
