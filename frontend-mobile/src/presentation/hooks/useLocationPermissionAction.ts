import { useTranslation } from "react-i18next";
import type { GeolocationState } from "@/presentation/hooks/ui";

export interface LocationPermissionAction {
  label: string;
  onPress: () => void;
}

/**
 * The enable-location action for screens with nearby content: the system prompt while it can
 * still be shown, the device settings once it is blocked, nothing when the location is known
 * or the device simply could not resolve it.
 */
export function useLocationPermissionAction(geo: GeolocationState): LocationPermissionAction | null {
  const { t } = useTranslation();
  if (geo.latitude !== null && geo.longitude !== null) return null;
  const canPrompt = geo.needsPermission || (geo.error === "permission_denied" && geo.canAskAgain);
  if (canPrompt) return { label: t("location.enable"), onPress: () => void geo.requestPermission() };
  if (geo.error === "permission_denied") return { label: t("common.openSettings"), onPress: geo.openSettings };
  return null;
}
