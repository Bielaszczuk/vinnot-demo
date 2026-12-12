import { useCallback } from "react";
import { useTranslation } from "react-i18next";
import { localizeCountryName } from "@/domain/location/countryNames";

/**
 * Returns a formatter that shows a stored (Spanish) country name in the active
 * UI language. Only for display: values sent to the API stay unchanged.
 */
export function useCountryName(): (storedName: string | null | undefined) => string {
  const { i18n } = useTranslation();
  const language = i18n?.language;
  return useCallback(
    (storedName: string | null | undefined) => localizeCountryName(storedName, language),
    [language],
  );
}

/**
 * Sorts a list of countries (or items with a stored country name) by the name shown in the
 * active UI language, so an English picker is not ordered by the Spanish names.
 */
export function useSortByCountryName(): <T>(items: readonly T[], storedName: (item: T) => string) => T[] {
  const { i18n } = useTranslation();
  const language = i18n?.language;
  return useCallback(
    <T,>(items: readonly T[], storedName: (item: T) => string) =>
      [...items].sort((left, right) =>
        localizeCountryName(storedName(left), language).localeCompare(
          localizeCountryName(storedName(right), language),
          language?.toLowerCase().startsWith("en") ? "en" : "es",
        ),
      ),
    [language],
  );
}
