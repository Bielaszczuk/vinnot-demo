/**
 * Review of AI catalog suggestions (#563): the pending queue, approving (with a catalog choice when the proposed
 * region or country matches no single entry) and rejecting, one decision at a time. A decided suggestion leaves the
 * list at once; refusal codes are translated, an outdated one stays with only "Reject" useful, and an unresolved one
 * opens the catalog picker. Verified sources open in the browser through the safe external link helper.
 */
import { useRef, useState } from "react";
import { useRouter } from "expo-router";
import { useTranslation } from "react-i18next";
import {
  catalogSuggestionErrorKey,
  isSuggestionSettled,
  toCatalogSuggestionApproval,
  type CatalogSuggestion,
} from "@/domain/admin/catalogSuggestion";
import type { PickerOption } from "@/presentation/components/forms/EntityPicker";
import { useExternalLink } from "@/presentation/hooks/useExternalLink";
import {
  useAdminCatalogSuggestions,
  useApproveCatalogSuggestion,
  useRejectCatalogSuggestion,
} from "@/presentation/hooks/queries/admin/useAdminCatalogSuggestions";
import { createWineDetailRoute } from "@/presentation/navigation/wineNavigation";
import { useToast } from "@/presentation/providers/ToastProvider";
import { getMutationErrorCode } from "@/presentation/store/mutationAdapter";

const PAGE_SIZE = 20;
/** Refusals the reviewer fixes in the picker. */
const PICKER_ERRORS: ReadonlySet<string> = new Set([
  "CATALOG_SUGGESTION_UNRESOLVED",
  "INVALID_CATALOG_SUGGESTION_CHOICE",
]);

const withId = (ids: ReadonlySet<string>, id: string): ReadonlySet<string> => new Set(ids).add(id);

export function useAdminCatalogSuggestionsViewModel() {
  const { t, i18n } = useTranslation();
  const router = useRouter();
  const { showSuccess, showError } = useToast();
  const openSource = useExternalLink();
  const [page, setPage] = useState(0);
  const [settled, setSettled] = useState<ReadonlySet<string>>(new Set());
  const [outdated, setOutdated] = useState<ReadonlySet<string>>(new Set());
  const [busyId, setBusyId] = useState<string | null>(null);
  const inFlight = useRef(false);
  const [pickerFor, setPickerFor] = useState<CatalogSuggestion | null>(null);
  const [choice, setChoiceState] = useState<PickerOption | null>(null);
  const [country, setCountryState] = useState<PickerOption | null>(null);
  const [pickerError, setPickerError] = useState<string | null>(null);

  const list = useAdminCatalogSuggestions(page, PAGE_SIZE);
  const approveMutation = useApproveCatalogSuggestion();
  const rejectMutation = useRejectCatalogSuggestion();
  const items = (list.currentData?.items ?? []).filter((item) => !settled.has(item.id));

  const openPicker = (suggestion: CatalogSuggestion, error: string | null) => {
    if (pickerFor?.id !== suggestion.id) {
      setChoiceState(null);
      setCountryState(null);
    }
    setPickerFor(suggestion);
    setPickerError(error);
  };
  const closePicker = () => {
    setPickerFor(null);
    setChoiceState(null);
    setCountryState(null);
    setPickerError(null);
  };
  const settle = (id: string) => {
    setSettled((ids) => withId(ids, id));
    if (page > 0 && items.length === 1) setPage(page - 1);
  };

  async function decide(suggestion: CatalogSuggestion, action: () => Promise<unknown>, successKey: string) {
    if (inFlight.current) return;
    inFlight.current = true;
    setBusyId(suggestion.id);
    try {
      await action();
      showSuccess(t(successKey));
      closePicker();
      settle(suggestion.id);
    } catch (error) {
      const code = getMutationErrorCode(error);
      const message = t(catalogSuggestionErrorKey(code));
      showError(message);
      if (isSuggestionSettled(code)) {
        closePicker();
        settle(suggestion.id);
      } else if (code === "CATALOG_SUGGESTION_OUTDATED") {
        closePicker();
        setOutdated((ids) => withId(ids, suggestion.id));
      } else if (code && PICKER_ERRORS.has(code)) {
        openPicker(suggestion, message);
      }
    } finally {
      inFlight.current = false;
      setBusyId(null);
    }
  }

  const approveWith = (suggestion: CatalogSuggestion, catalogId: string | null) =>
    decide(
      suggestion,
      () => approveMutation.mutateAsync({ id: suggestion.id, wineId: suggestion.wineId, catalogId }),
      "admin.catalogSuggestions.approved",
    );

  const approve = async (suggestion: CatalogSuggestion) => {
    if (inFlight.current) return;
    const approval = toCatalogSuggestionApproval(suggestion, null);
    if (!approval.ok) {
      openPicker(suggestion, null);
      return;
    }
    await approveWith(suggestion, approval.catalogId);
  };

  const reject = (suggestion: CatalogSuggestion) =>
    decide(
      suggestion,
      () => rejectMutation.mutateAsync({ id: suggestion.id, wineId: suggestion.wineId }),
      "admin.catalogSuggestions.rejected",
    );

  const confirmChoice = async () => {
    if (!pickerFor) return;
    const approval = toCatalogSuggestionApproval(pickerFor, choice?.id ?? null);
    if (!approval.ok) {
      setPickerError(t("admin.catalogSuggestions.choiceRequired"));
      return;
    }
    await approveWith(pickerFor, approval.catalogId);
  };

  return {
    t,
    page,
    setPage,
    totalPages: Math.ceil((list.data?.totalItems ?? 0) / PAGE_SIZE),
    list,
    items,
    busyId,
    isOutdated: (id: string) => outdated.has(id),
    approve,
    reject,
    openWine: (suggestion: CatalogSuggestion) => router.push(createWineDetailRoute(suggestion.wineId)),
    openSource,
    formatDate: (iso: string) => new Date(iso).toLocaleDateString(i18n.resolvedLanguage ?? i18n.language),
    picker: {
      suggestion: pickerFor,
      choice,
      setChoice: (option: PickerOption | null) => {
        setChoiceState(option);
        setPickerError(null);
      },
      /** Region suggestions pick the country first; changing it drops a region of the previous one. */
      country,
      setCountry: (option: PickerOption | null) => {
        setCountryState(option);
        setChoiceState(null);
      },
      error: pickerError,
      busy: !!pickerFor && busyId === pickerFor.id,
      close: () => {
        if (!inFlight.current) closePicker();
      },
      confirm: confirmChoice,
    },
  };
}

export type AdminCatalogSuggestionsViewModel = ReturnType<typeof useAdminCatalogSuggestionsViewModel>;
