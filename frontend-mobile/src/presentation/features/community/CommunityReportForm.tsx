/**
 * CommunityReportForm — reason, details and privacy note for a community report.
 * Callers own the mutation; the form only keeps the draft while it is mounted.
 */
import { useState } from "react";
import { StyleSheet, Text, View, type StyleProp, type ViewStyle } from "react-native";
import { useTranslation } from "react-i18next";
import { Button } from "@/presentation/components/ui/Button";
import { Chip } from "@/presentation/components/ui/Chip";
import { TextField } from "@/presentation/components/ui/TextField";
import {
  reportReasons,
  type ReportInput,
  type ReportReason,
  type ReportTargetType,
} from "@/domain/community/community.types";
import { lightTokens, radii } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

export interface ReportDraft {
  reason: ReportReason;
  description: string;
}

/** A user report targets the author; any other report targets the content itself. */
export function toReportInput(
  type: ReportTargetType,
  targetId: string,
  authorId: string | undefined,
  draft: ReportDraft,
): ReportInput {
  return {
    targetType: type,
    targetId: type === "USER" ? (authorId ?? targetId) : targetId,
    reason: draft.reason,
    description: draft.description,
  };
}

/** The report draft, owned by whoever renders the send action (the sheet pins it in its footer). */
export function useReportDraft() {
  const [reason, setReason] = useState<ReportReason>("SPAM");
  const [description, setDescription] = useState("");
  return {
    reason,
    setReason,
    description,
    setDescription,
    /** "Other" needs a few words saying what is wrong. */
    needsDetails: reason === "OTHER" && !description.trim(),
    value: { reason, description } as ReportDraft,
    reset: () => {
      setReason("SPAM");
      setDescription("");
    },
  };
}

export type ReportDraftState = ReturnType<typeof useReportDraft>;

/** Send and cancel for a report draft; the sheet renders them in its pinned footer. */
export function ReportFormActions({
  draft,
  pending,
  loading,
  onSubmit,
  onCancel,
  style,
}: {
  draft: ReportDraftState;
  pending: boolean;
  loading?: boolean;
  onSubmit: (draft: ReportDraft) => void;
  onCancel: () => void;
  style?: StyleProp<ViewStyle>;
}) {
  const { t } = useTranslation();
  return (
    <View style={style ?? styles.actions}>
      <Button fullWidth loading={loading} disabled={pending || draft.needsDetails} onPress={() => onSubmit(draft.value)}>
        {t(pending && !loading ? "community.pending" : "community.send")}
      </Button>
      <Button variant="ghost" fullWidth disabled={pending} onPress={onCancel}>
        {t("community.cancel")}
      </Button>
    </View>
  );
}

export function CommunityReportForm({
  pending,
  layout = "inline",
  error,
  draft: ownedDraft,
  onSubmit,
  onCancel,
}: {
  pending: boolean;
  /** "sheet" renders inputs that cooperate with the bottom-sheet keyboard handling. */
  layout?: "inline" | "sheet";
  /** Already translated error, shown inside the form (sheet layout). */
  error?: string;
  /** A draft owned by the caller, which then renders `ReportFormActions` itself. */
  draft?: ReportDraftState;
  onSubmit: (draft: ReportDraft) => void;
  onCancel: () => void;
}) {
  const { t } = useTranslation();
  const localDraft = useReportDraft();
  const draft = ownedDraft ?? localDraft;
  const { reason, setReason, description, setDescription } = draft;
  const inSheet = layout === "sheet";
  return (
    <View style={inSheet ? styles.sheetForm : styles.form}>
      <Text style={styles.note}>{t("community.privacy")}</Text>
      <Text style={styles.label}>{t("community.reason")}</Text>
      <View accessibilityRole="radiogroup" style={styles.choices}>
        {reportReasons.map((value) => (
          <Chip
            key={value}
            role="radio"
            label={t(`community.reasons.${value}`)}
            selected={reason === value}
            disabled={pending}
            onPress={() => setReason(value)}
          />
        ))}
      </View>
      <TextField
        label={t("community.details")}
        value={description}
        maxLength={2000}
        multiline
        editable={!pending}
        onChangeText={setDescription}
        // "Other" cannot be sent without a few words: say so instead of only disabling Send.
        hint={draft.needsDetails ? t("community.detailsRequired") : undefined}
        style={styles.details}
      />
      {inSheet && !!error && (
        <Text accessibilityRole="alert" style={styles.error}>
          {error}
        </Text>
      )}
      {!ownedDraft && (
        <ReportFormActions draft={draft} pending={pending} loading={inSheet && pending}
          onSubmit={onSubmit} onCancel={onCancel} />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  form: {
    padding: 16,
    gap: 12,
    borderWidth: 1,
    borderColor: lightTokens.borderSoft,
    borderRadius: radii.lg,
    backgroundColor: lightTokens.surfaceDefault,
  },
  sheetForm: { gap: 12 },
  note: { ...textStyles.bodySmall, color: lightTokens.textTertiary },
  label: { ...textStyles.labelLarge, color: lightTokens.textPrimary },
  choices: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  details: { minHeight: 96, textAlignVertical: "top" },
  actions: { gap: 10, marginTop: 4 },
  error: { ...textStyles.bodySmall, color: lightTokens.textDanger },
});
