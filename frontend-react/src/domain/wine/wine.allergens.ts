/**
 * Wine allergens as the catalog stores them. The admin form saves codes
 * (`SULFITES`, ...), while older or enriched wines hold a word in Spanish or
 * English. Both resolve to the code, so the detail page can show every allergen
 * in the interface language; an unknown value is shown as stored.
 */
const ALLERGEN_ALIASES: Readonly<Record<string, readonly string[]>> = {
  SULFITES: ['sulfites', 'sulfitos', 'sulphites', 'sulfite', 'sulfito', 'contains sulfites', 'contiene sulfitos'],
  EGG: ['egg', 'eggs', 'huevo', 'huevos', 'clara de huevo', 'egg white'],
  MILK: ['milk', 'leche', 'lactosa', 'lactose'],
  CASEIN: ['casein', 'caseina'],
  GELATIN: ['gelatin', 'gelatina'],
  ISINGLASS: ['isinglass', 'ictiocola', 'cola de pescado'],
  LYSOZYME: ['lysozyme', 'lisozima'],
  WHEAT_PROTEIN: ['wheat protein', 'proteina de trigo', 'gluten', 'wheat', 'trigo'],
}

function normalize(value: string): string {
  return value.normalize('NFD').replace(/[̀-ͯ]/g, '').trim().toLowerCase().replace(/[_\s]+/g, ' ')
}

const CODE_BY_ALIAS: ReadonlyMap<string, string> = new Map(
  Object.entries(ALLERGEN_ALIASES).flatMap(([code, aliases]) => [[normalize(code), code], ...aliases.map((alias) => [normalize(alias), code] as const)]),
)

/** The allergen code for a stored value (code or Spanish/English word), or `null` when unknown. */
export function wineAllergenCode(value: string): string | null {
  return CODE_BY_ALIAS.get(normalize(value)) ?? null
}
