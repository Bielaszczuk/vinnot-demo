import { formatDate, formatPrice } from "@/shared/i18n/format";
/**
 * Cellar presentation helpers.
 */
/** A cellar amount in pesos without cents, in the app language; "—" for no price. */
export function formatCurrency(value: number | null | undefined, language: string | null | undefined): string {
  if (value == null || value <= 0) return "—";
  // Whole prices without decimals; a price with cents keeps them ("$ 1.500,50"), never rounded away.
  const fraction = Number.isInteger(value)
    ? { minimumFractionDigits: 0, maximumFractionDigits: 0 }
    : { minimumFractionDigits: 2, maximumFractionDigits: 2 };
  return formatPrice(value, "ARS", language, fraction);
}

export function formatAddedDate(date: Date, language: string | null | undefined): string {
  return formatDate(date, language);
}
