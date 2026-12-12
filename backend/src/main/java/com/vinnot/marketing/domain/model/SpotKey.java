package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The closed catalog of spot illustrations a content slide may show (#556): one watercolor spot per concept, keyed by a
 * kebab-case code that names its art file. A slide without a spot, or with one the renderer has no art for yet, keeps the
 * pillar vignette.
 */
public enum SpotKey {
    SOIL_LIMESTONE("soil-limestone", "Suelo calcáreo", "Limestone soil"),
    SOIL_CLAY("soil-clay", "Suelo arcilloso", "Clay soil"),
    SOIL_GRANITE("soil-granite", "Suelo granítico", "Granite soil"),
    SOIL_SLATE("soil-slate", "Suelo de pizarra", "Slate soil"),
    SUN_CLIMATE("sun-climate", "Sol y clima", "Sun and climate"),
    RELIEF_ALTITUDE("relief-altitude", "Relieve y altura", "Relief and altitude"),
    RAIN("rain", "Lluvia", "Rain"),
    BARREL("barrel", "Barrica", "Barrel"),
    STEEL_TANK("steel-tank", "Tanque de acero", "Steel tank"),
    MAP_VINEYARD("map-vineyard", "Mapa de viñedo", "Vineyard map"),
    VINE_SPRING("vine-spring", "Vid en primavera", "Vine in spring"),
    VINE_SUMMER("vine-summer", "Vid en verano", "Vine in summer"),
    VINE_AUTUMN("vine-autumn", "Vid en otoño", "Vine in autumn"),
    VINE_WINTER("vine-winter", "Vid en invierno", "Vine in winter"),
    THERMOMETER("thermometer", "Termómetro", "Thermometer"),
    GRAPE_MALBEC("grape-malbec", "Uva Malbec", "Malbec grape"),
    GRAPE_CABERNET_SAUVIGNON("grape-cabernet-sauvignon", "Uva Cabernet Sauvignon", "Cabernet Sauvignon grape"),
    GRAPE_MERLOT("grape-merlot", "Uva Merlot", "Merlot grape"),
    GRAPE_SYRAH("grape-syrah", "Uva Syrah", "Syrah grape"),
    GRAPE_TEMPRANILLO("grape-tempranillo", "Uva Tempranillo", "Tempranillo grape"),
    GRAPE_PINOT_NOIR("grape-pinot-noir", "Uva Pinot Noir", "Pinot Noir grape"),
    GRAPE_CHARDONNAY("grape-chardonnay", "Uva Chardonnay", "Chardonnay grape"),
    GRAPE_SAUVIGNON_BLANC("grape-sauvignon-blanc", "Uva Sauvignon Blanc", "Sauvignon Blanc grape"),
    GRAPE_TORRONTES("grape-torrontes", "Uva Torrontés", "Torrontés grape"),
    GLASS_WHITE("glass-white", "Copa de blanco", "Glass of white"),
    GLASS_ROSE("glass-rose", "Copa de rosado", "Glass of rosé"),
    GLASS_RED("glass-red", "Copa de tinto", "Glass of red"),
    GLASS_ORANGE("glass-orange", "Copa de naranjo", "Glass of orange wine"),
    AROMA_RED_FRUIT("aroma-red-fruit", "Aroma a fruta roja", "Red fruit aroma"),
    AROMA_BLACK_FRUIT("aroma-black-fruit", "Aroma a fruta negra", "Black fruit aroma"),
    AROMA_CITRUS("aroma-citrus", "Aroma cítrico", "Citrus aroma"),
    AROMA_FLORAL("aroma-floral", "Aroma floral", "Floral aroma"),
    AROMA_SPICE("aroma-spice", "Aroma especiado", "Spice aroma"),
    AROMA_WOOD("aroma-wood", "Aroma a madera", "Wood aroma"),
    FOOD_CHEESE("food-cheese", "Quesos", "Cheese"),
    FOOD_RED_MEAT("food-red-meat", "Carnes rojas", "Red meat"),
    FOOD_POULTRY("food-poultry", "Aves", "Poultry"),
    FOOD_FISH("food-fish", "Pescados", "Fish"),
    FOOD_VEGETABLES("food-vegetables", "Verduras", "Vegetables"),
    FOOD_DESSERT("food-dessert", "Postres", "Desserts");

    private final String code;
    private final String spanish;
    private final String english;

    SpotKey(String code, String spanish, String english) {
        this.code = code;
        this.spanish = spanish;
        this.english = english;
    }

    /** The kebab-case code the API, the stored copy and the art file use. */
    public String code() {
        return code;
    }

    /** What the spot shows, in {@code language}: the name the admin editors use, also read in each slide's alt text. */
    public String label(PostLanguage language) {
        return language == PostLanguage.EN ? english : spanish;
    }

    /** The spot of a code, ignoring case and surrounding spaces; empty for a blank or unknown code. */
    public static Optional<SpotKey> find(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return Optional.empty();
        }
        String wanted = code.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(spot -> spot.code.equals(wanted)).findFirst();
    }

    /** The spot of a code, null for a blank one; an unknown code breaks the copy. */
    public static SpotKey fromCode(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return null;
        }
        return find(code).orElseThrow(() -> new InvalidPostCopyException("unknown spot " + code.strip()));
    }
}
