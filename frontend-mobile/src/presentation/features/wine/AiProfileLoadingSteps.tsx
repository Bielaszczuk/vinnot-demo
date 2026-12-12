import {
  BottleWine,
  ClipboardPenLine,
  Eye,
  ScanFace,
  Wine,
} from "lucide-react-native";
import { useTranslation } from "react-i18next";
import { useProgressiveStep } from "@/presentation/hooks/useProgressiveStep";
import {
  WineProcessJourney,
  type WineProcessStep,
} from "@/presentation/features/wine/WineProcessJourney";
import { AI_PROFILE_STAGE_INTERVAL_MS } from "@/presentation/features/wine/wineProcessTiming";
import { wineSceneLooks } from "@/presentation/features/wine/wineSceneLook";
import type { WineType } from "@/domain/wine/wine.types";

/** `wineType` sets the glass, wine and bottle drawn; a red wine until it is known. */
export function AiProfileLoadingSteps({ wineType }: { wineType?: WineType | null } = {}) {
  const { t } = useTranslation();
  const steps: WineProcessStep[] = [
    {
      key: "uncork",
      label: t("wineDetails.aiLoading.uncork"),
      icon: BottleWine,
      scene: "uncork",
    },
    {
      key: "visual",
      label: t("wineDetails.aiLoading.visual"),
      icon: Eye,
      scene: "visual",
    },
    {
      key: "bouquet",
      label: t("wineDetails.aiLoading.bouquet"),
      icon: ScanFace,
      scene: "bouquet",
    },
    {
      key: "taste",
      label: t("wineDetails.aiLoading.taste"),
      icon: Wine,
      scene: "taste",
    },
    {
      key: "report",
      label: t("wineDetails.aiLoading.report"),
      icon: ClipboardPenLine,
      scene: "report",
    },
  ];
  const activeStep = useProgressiveStep({
    stepCount: steps.length,
    intervalMs: AI_PROFILE_STAGE_INTERVAL_MS,
  });

  return (
    <WineProcessJourney
      eyebrow={t("wineDetails.aiSommelier")}
      title={t("wineDetails.aiLoading.title")}
      subtitle={t("wineDetails.aiLoading.subtitle")}
      steps={steps}
      activeStep={activeStep}
      looks={wineSceneLooks(wineType)}
    />
  );
}
