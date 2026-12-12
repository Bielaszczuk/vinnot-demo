/**
 * Catalog entry a reviewer applies when an AI-proposed region or country matches no single catalog entry: a country,
 * or a country and then one of its regions.
 */
import { StyleSheet, View } from "react-native";
import { useTranslation } from "react-i18next";
import type { CatalogSuggestionField } from "@/domain/admin/catalogSuggestion";
import { EntityPicker, type PickerOption } from "@/presentation/components/forms/EntityPicker";
import { useAdminCountries, useAdminRegions } from "@/presentation/hooks/queries/admin";
import { useCountryName, useSortByCountryName } from "@/presentation/hooks/useCountryName";
import { spacing } from "@/shared/theme/tokens";

export interface CatalogSuggestionChoiceProps {
  field: CatalogSuggestionField;
  /** Region suggestions only: the country whose regions are listed. */
  country: PickerOption | null;
  onCountryChange: (option: PickerOption | null) => void;
  value: PickerOption | null;
  onChange: (option: PickerOption | null) => void;
  error?: string;
  disabled?: boolean;
}

export function CatalogSuggestionChoice({
  field,
  country,
  onCountryChange,
  value,
  onChange,
  error,
  disabled = false,
}: CatalogSuggestionChoiceProps) {
  const { t } = useTranslation();
  const countryName = useCountryName();
  const sortByCountryName = useSortByCountryName();
  const countries = useAdminCountries();
  const isRegion = field === "REGION";
  const regions = useAdminRegions(isRegion ? country?.id : undefined);
  const countryOptions = sortByCountryName(countries.data, (item) => item.name).map((item) => ({
    id: item.id,
    label: countryName(item.name),
  }));

  if (!isRegion) {
    return (
      <EntityPicker
        label={t("admin.catalogSuggestions.fields.COUNTRY")}
        placeholder={t("admin.catalogSuggestions.chooseCountry")}
        options={countryOptions}
        loading={countries.isLoading}
        value={value}
        onChange={onChange}
        error={error}
        disabled={disabled}
      />
    );
  }
  return (
    <View style={styles.container}>
      <EntityPicker
        label={t("admin.catalogSuggestions.regionCountry")}
        placeholder={t("admin.catalogSuggestions.chooseCountry")}
        options={countryOptions}
        loading={countries.isLoading}
        value={country}
        onChange={onCountryChange}
        disabled={disabled}
      />
      <EntityPicker
        label={t("admin.catalogSuggestions.fields.REGION")}
        placeholder={t(country ? "admin.catalogSuggestions.chooseRegion" : "admin.catalogSuggestions.chooseCountryFirst")}
        options={regions.data.map((item) => ({ id: item.id, label: item.name }))}
        loading={regions.isFetching}
        value={value}
        onChange={onChange}
        error={error}
        disabled={disabled || !country}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { gap: spacing[4] },
});
