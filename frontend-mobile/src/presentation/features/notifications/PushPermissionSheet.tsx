/**
 * PushPermissionSheet — a short ask to turn notifications on: a title, one line and two buttons. It appears before
 * the system prompt, and reminds a member whose notifications are off (with the way to turn them back on).
 */
import { useEffect, useRef } from "react";
import { StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import {
  BottomSheetBackdrop,
  BottomSheetModal,
  BottomSheetScrollView,
} from "@/presentation/components/ui/BottomSheet";
import { Button } from "@/presentation/components/ui/Button";
import { useFitContentSnapPoint } from "@/presentation/components/ui/useFitContentSnapPoint";
import { ImageWithFallback } from "@/presentation/components/ui/ImageWithFallback";
import { illustrations } from "@/shared/illustrations";
import { lightTokens } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

/**
 * `event`: after a confirmed ticket; `intro`: the first launch; `enable` and `settings`: the cold-start reminder
 * while notifications are off (the system can still ask, or only the system settings can turn them on).
 */
export type PushPermissionSheetVariant = "event" | "intro" | "enable" | "settings";

export interface PushPermissionSheetProps {
  visible: boolean;
  variant?: PushPermissionSheetVariant;
  busy?: boolean;
  onAllow: () => void;
  onDismiss: () => void;
}

interface SheetCopy {
  title: string;
  body: string;
  allow: string;
  later: string;
}

const LAUNCH: SheetCopy = {
  title: "pushNotifications.launch.title",
  body: "pushNotifications.launch.body",
  allow: "pushNotifications.launch.allow",
  later: "pushNotifications.launch.later",
};

const COPY: Record<PushPermissionSheetVariant, SheetCopy> = {
  event: {
    title: "pushNotifications.prompt.title",
    body: "pushNotifications.prompt.body",
    allow: "pushNotifications.prompt.allow",
    later: "pushNotifications.prompt.later",
  },
  intro: LAUNCH,
  enable: LAUNCH,
  settings: {
    ...LAUNCH,
    body: "pushNotifications.reminder.settingsBody",
    allow: "pushNotifications.reminder.openSettings",
  },
};

export function PushPermissionSheet({
  visible,
  variant = "event",
  busy = false,
  onAllow,
  onDismiss,
}: PushPermissionSheetProps) {
  const { t } = useTranslation();
  const sheetRef = useRef<BottomSheetModal>(null);
  const copy = COPY[variant];
  // Half height, grown to the content when that would cut Not now (a 667-point iPhone SE). The shared
  // sheet reaches the bottom edge and pads above the home indicator.
  const { snapPoints, onContentSizeChange } = useFitContentSnapPoint(0.5);

  useEffect(() => {
    if (visible) sheetRef.current?.present();
    else sheetRef.current?.dismiss();
  }, [visible]);

  return (
    <BottomSheetModal
      ref={sheetRef}
      snapPoints={snapPoints}
      showBackButton={false}
      enablePanDownToClose={!busy}
      onDismiss={onDismiss}
      backdropComponent={(props) => (
        <BottomSheetBackdrop {...props} appearsOnIndex={0} disappearsOnIndex={-1} />
      )}
      backgroundStyle={styles.sheetBackground}
      handleIndicatorStyle={styles.handle}
    >
      <BottomSheetScrollView contentContainerStyle={styles.content} onContentSizeChange={onContentSizeChange}>
        {/* Decorative: the heading carries the meaning. Small, so the sheet stays short. */}
        <View
          style={styles.art}
          accessible={false}
          accessibilityElementsHidden
          importantForAccessibility="no-hide-descendants"
        >
          <ImageWithFallback fallbackSource={illustrations.notifications} style={styles.artImage} />
        </View>
        <View style={styles.copy}>
          <Text style={styles.title} accessibilityRole="header">
            {t(copy.title)}
          </Text>
          <Text style={styles.body}>{t(copy.body)}</Text>
        </View>
        <View style={styles.actions}>
          <Button fullWidth loading={busy} onPress={onAllow} accessibilityLabel={t(copy.allow)}>
            {t(copy.allow)}
          </Button>
          <Button
            variant="ghost"
            fullWidth
            disabled={busy}
            onPress={onDismiss}
            accessibilityLabel={t(copy.later)}
          >
            {t(copy.later)}
          </Button>
        </View>
      </BottomSheetScrollView>
    </BottomSheetModal>
  );
}

const styles = StyleSheet.create({
  sheetBackground: { backgroundColor: lightTokens.surfaceDefault },
  handle: { backgroundColor: lightTokens.borderStrong },
  content: { gap: 20, paddingHorizontal: 20, paddingTop: 12 },
  art: { width: "100%", alignItems: "center" },
  artImage: { width: 96, height: 72 },
  copy: { gap: 8, alignItems: "center" },
  title: { ...textStyles.headingSmall, color: lightTokens.textPrimary, textAlign: "center" },
  body: { ...textStyles.bodyMedium, color: lightTokens.textTertiary, textAlign: "center" },
  actions: { gap: 10, marginTop: 4 },
});
