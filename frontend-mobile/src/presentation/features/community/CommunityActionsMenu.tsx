/**
 * CommunityActionsMenu — a three-dots trigger that gathers report and block
 * actions in a bottom sheet, so content cards stay free of action links.
 */
import { useRef, useState, type ReactNode } from "react";
import { Alert, Pressable, StyleSheet, Text, View } from "react-native";
import { Ban, Flag, MoreHorizontal, UserX } from "lucide-react-native";
import { useTranslation } from "react-i18next";
import {
  BottomSheetBackdrop,
  BottomSheetModal,
  BottomSheetScrollView,
  BottomSheetStickyFooter,
} from "@/presentation/components/ui/BottomSheet";
import type { useCommunityActions } from "@/presentation/hooks/queries/community/useCommunity";
import { useToast } from "@/presentation/providers/ToastProvider";
import { EmptyState } from "@/presentation/components/ui/Feedback";
import { useFitContentSnapPoint } from "@/presentation/components/ui/useFitContentSnapPoint";
import type { ReportTargetType } from "@/domain/community/community.types";
import { lightTokens, radii, wine } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";
import { communityErrorKey } from "./communityErrorKey";
import {
  CommunityReportForm,
  ReportFormActions,
  toReportInput,
  useReportDraft,
  type ReportDraft,
} from "./CommunityReportForm";

type CommunityActionState = ReturnType<typeof useCommunityActions>;

const REPORTING_SNAP_POINTS = ["85%"];

/** On a user profile the report is about the person: "Report user", as the sheet title and the web say. */
export function reportLabelKey(targetType: ReportTargetType) {
  return targetType === "USER" ? "community.reportUser" : "community.report";
}

/** Visible options and the caller's mutations, shared by both action variants. */
export interface CommunityActionOptions {
  targetType: ReportTargetType;
  targetId: string;
  authorId?: string;
  canReportUser: boolean;
  canBlock: boolean;
  report: CommunityActionState["report"];
  block: CommunityActionState["block"];
}

export function CommunityActionsMenu({
  targetType,
  targetId,
  authorId,
  canReportUser,
  canBlock,
  report,
  block,
}: CommunityActionOptions) {
  const { t } = useTranslation();
  const { showSuccess, showError } = useToast();
  const sheetRef = useRef<BottomSheetModal>(null);
  const [reporting, setReporting] = useState<ReportTargetType | null>(null);
  // A sent report is confirmed inside the sheet, so the receipt is seen rather than a passing toast.
  const [sent, setSent] = useState(false);
  // The menu and the receipt grow to their content when the declared height would cut their last
  // button (a 667-point iPhone SE); the report form keeps its tall sheet with pinned actions.
  const fitted = useFitContentSnapPoint(sent ? 0.56 : 0.46);
  const snapPoints = reporting ? REPORTING_SNAP_POINTS : fitted.snapPoints;
  const pending = report.isPending || block.isPending;
  const draft = useReportDraft();

  const open = () => {
    report.reset();
    setReporting(null);
    setSent(false);
    sheetRef.current?.present();
  };
  const dismiss = () => sheetRef.current?.dismiss();
  const startReport = (type: ReportTargetType) => {
    report.reset();
    draft.reset();
    setReporting(type);
  };
  const submit = async (draft: ReportDraft) => {
    if (!reporting) return;
    try {
      await report.mutateAsync(toReportInput(reporting, targetId, authorId, draft));
      setReporting(null);
      setSent(true);
    } catch {
      /* Keep the sheet and its draft open; the mutation error renders inside the form. */
    }
  };
  const blockUser = () => {
    if (!authorId) return;
    dismiss();
    Alert.alert(t("community.block"), t("community.blockConfirm"), [
      { text: t("community.cancel"), style: "cancel" },
      {
        text: t("community.block"),
        style: "destructive",
        onPress: () =>
          block.mutate(authorId, {
            onSuccess: () => showSuccess(t("community.blocked")),
            onError: (error) => showError(t(communityErrorKey(error))),
          }),
      },
    ]);
  };

  return (
    <>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t("community.moreOptions")}
        disabled={pending}
        hitSlop={4}
        onPress={open}
        style={styles.trigger}
      >
        <MoreHorizontal size={18} color={lightTokens.textTertiary} />
      </Pressable>
      <BottomSheetModal
        ref={sheetRef}
        snapPoints={snapPoints}
        enablePanDownToClose={!pending}
        // Both views offer their own Cancel; a Back button as well would repeat it.
        showBackButton={false}
        onDismiss={() => {
          setReporting(null);
          setSent(false);
        }}
        backdropComponent={(props) => (
          <BottomSheetBackdrop
            {...props}
            appearsOnIndex={0}
            disappearsOnIndex={-1}
            pressBehavior={pending ? "none" : "close"}
          />
        )}
        backgroundStyle={styles.sheetBackground}
        handleIndicatorStyle={styles.handle}
        // While reporting, send and cancel stay pinned above the keyboard.
        footerComponent={
          reporting
            ? (props) => (
                <BottomSheetStickyFooter {...props} style={styles.footer}>
                  <ReportFormActions
                    draft={draft}
                    pending={report.isPending}
                    loading={report.isPending}
                    onSubmit={(value) => {
                      void submit(value);
                    }}
                    onCancel={() => setReporting(null)}
                    style={styles.footerActions}
                  />
                </BottomSheetStickyFooter>
              )
            : undefined
        }
      >
        <BottomSheetScrollView
          contentContainerStyle={[styles.content, reporting && styles.reportingContent]}
          keyboardShouldPersistTaps="handled"
          onContentSizeChange={fitted.onContentSizeChange}
        >
          {reporting ? (
            <>
              <Text style={styles.title}>{t(reportLabelKey(reporting))}</Text>
              <CommunityReportForm
                layout="sheet"
                draft={draft}
                pending={report.isPending}
                error={report.isError ? t(communityErrorKey(report.error)) : undefined}
                onSubmit={(draft) => {
                  void submit(draft);
                }}
                onCancel={() => setReporting(null)}
              />
            </>
          ) : sent ? (
            <EmptyState
              compact
              illustration="community"
              title={t("community.sent")}
              description={t("community.receiptHelp")}
              action={{ label: t("common.close"), onPress: dismiss, variant: "primary" }}
              style={styles.sent}
            />
          ) : (
            <View style={styles.options}>
              <MenuOption
                icon={<Flag size={18} color={wine[700]} />}
                label={t(reportLabelKey(targetType))}
                disabled={pending}
                onPress={() => startReport(targetType)}
              />
              {canReportUser && (
                <MenuOption
                  icon={<UserX size={18} color={wine[700]} />}
                  label={t("community.reportUser")}
                  disabled={pending}
                  onPress={() => startReport("USER")}
                />
              )}
              {canBlock && (
                <MenuOption
                  icon={<Ban size={18} color={lightTokens.danger} />}
                  label={t("community.block")}
                  danger
                  disabled={pending}
                  onPress={blockUser}
                />
              )}
              <Pressable
                accessibilityRole="button"
                onPress={dismiss}
                style={[styles.option, styles.cancel]}
              >
                <Text style={styles.cancelText}>{t("community.cancel")}</Text>
              </Pressable>
            </View>
          )}
        </BottomSheetScrollView>
      </BottomSheetModal>
    </>
  );
}

function MenuOption({
  icon,
  label,
  danger = false,
  disabled,
  onPress,
}: {
  icon: ReactNode;
  label: string;
  danger?: boolean;
  disabled: boolean;
  onPress: () => void;
}) {
  return (
    <Pressable
      accessibilityRole="button"
      disabled={disabled}
      onPress={onPress}
      style={styles.option}
    >
      {icon}
      <Text style={[styles.optionText, danger && styles.dangerText]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  sent: { flex: 0, paddingHorizontal: 0 },
  trigger: {
    width: 36,
    height: 36,
    borderRadius: radii.full,
    alignItems: "center",
    justifyContent: "center",
  },
  sheetBackground: { backgroundColor: lightTokens.surfaceDefault },
  handle: { backgroundColor: lightTokens.borderStrong },
  content: { gap: 16, paddingHorizontal: 20, paddingBottom: 32 },
  // Room under the details so the two pinned actions never cover them.
  reportingContent: { paddingBottom: 160 },
  footer: { flexDirection: "column" },
  footerActions: { gap: 10 },
  title: { ...textStyles.headingSmall, color: lightTokens.textPrimary },
  options: { gap: 4 },
  option: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    minHeight: 52,
    paddingHorizontal: 12,
    borderRadius: radii.md,
  },
  optionText: { ...textStyles.labelLarge, color: lightTokens.textPrimary },
  dangerText: { color: lightTokens.danger },
  cancel: { justifyContent: "center", marginTop: 4 },
  cancelText: { ...textStyles.labelLarge, color: lightTokens.textSecondary },
});
