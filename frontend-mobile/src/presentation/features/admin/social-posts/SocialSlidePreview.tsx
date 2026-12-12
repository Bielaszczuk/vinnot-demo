/**
 * The text preview of one content slide before it is rendered (#556): its spot illustration (both sides on a versus
 * slide), the headline, the caption strip and the mini-chart. A slide without a layout keeps the plain card.
 */
import { Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import type { SocialPostSlide } from "@/domain/admin/socialPost";
import { MiniChartView } from "./MiniChartView";
import { SpotIllustration } from "./SpotIllustration";
import { socialPostStyles as styles } from "./socialPostStyles";

export function SocialSlidePreview({ slide, index }: { slide: SocialPostSlide; index: number }) {
  const { t } = useTranslation();
  return (
    <View testID={`social-slide-preview-${index}`} style={styles.previewSlide}>
      <Text style={styles.label}>
        {t("admin.socialPosts.detail.slide", { index })}
        {slide.layout ? ` · ${t(`admin.socialPosts.layouts.${slide.layout}`)}` : ""}
      </Text>
      {(slide.spot || slide.versusSpot) && (
        <View style={styles.row}>
          {slide.spot && <SpotIllustration spot={slide.spot} />}
          {slide.layout === "VERSUS" && slide.versusSpot && <SpotIllustration spot={slide.versusSpot} />}
        </View>
      )}
      <Text style={styles.rowTitle}>{slide.title}</Text>
      <Text style={styles.body}>{slide.body}</Text>
      {slide.chart && <MiniChartView chart={slide.chart} />}
    </View>
  );
}
