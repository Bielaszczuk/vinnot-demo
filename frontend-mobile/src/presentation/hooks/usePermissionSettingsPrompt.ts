import { useCallback } from "react";
import { Alert, Linking } from "react-native";
import { useTranslation } from "react-i18next";

/**
 * Explains a denied device permission and offers the system settings, the only place
 * where a permission the person refused can be granted again.
 */
export function usePermissionSettingsPrompt() {
  const { t } = useTranslation();
  return useCallback(
    (title: string, message: string) => {
      Alert.alert(title, message, [
        { text: t("common.cancel"), style: "cancel" },
        { text: t("common.openSettings"), onPress: () => void Linking.openSettings().catch(() => undefined) },
      ]);
    },
    [t],
  );
}
