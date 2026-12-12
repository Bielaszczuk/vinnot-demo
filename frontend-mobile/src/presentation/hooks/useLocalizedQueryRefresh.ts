import { useEffect } from "react";
import { requestLanguageTags } from "@/application/operations";
import { appApi } from "@/presentation/store/api";
import { useAppDispatch } from "@/presentation/store/hooks";
import i18n from "@/shared/i18n";
import { resolveAccountLanguage } from "@/shared/i18n/language";

/**
 * Refetches the cached queries the backend localizes from the app language whenever that language
 * really changes (es <-> en), so texts such as submission reasons follow the switch.
 *
 * It listens on the shared i18next instance (the one the HTTP client reads Accept-Language from)
 * rather than the render snapshot `useTranslation` returns, and the event fires once i18next has
 * applied the new language, so the refetch already sends it.
 */
export function useLocalizedQueryRefresh(): void {
  const dispatch = useAppDispatch();

  useEffect(() => {
    let current = resolveAccountLanguage(i18n.resolvedLanguage ?? i18n.language);
    const onLanguageChanged = (language: string) => {
      const next = resolveAccountLanguage(language);
      if (next === current) return;
      current = next;
      dispatch(appApi.util.invalidateTags([...requestLanguageTags]));
    };
    i18n.on("languageChanged", onLanguageChanged);
    return () => i18n.off("languageChanged", onLanguageChanged);
  }, [dispatch]);
}
