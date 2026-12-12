/**
 * Draws a slide's spot illustration by its catalog code (#556). The watercolor art is not delivered yet, so every
 * code shows a neutral placeholder with the spot's name; when the art lands, `SPOT_ART` maps each code to its image
 * and nothing else changes.
 */
import { Image, StyleSheet, Text, View, type ImageSourcePropType } from "react-native";
import { useTranslation } from "react-i18next";
import type { SpotKey } from "@/domain/admin/socialSlideDesign";
import { lightTokens, radii } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

/** The art of each spot once it exists; a code without art keeps the placeholder. */
export const SPOT_ART: Partial<Record<SpotKey, ImageSourcePropType>> = {};

export function SpotIllustration({ spot, size = 72 }: { spot: SpotKey; size?: number }) {
  const { t } = useTranslation();
  const name = t(`admin.socialPosts.spots.${spot}`);
  const art = SPOT_ART[spot];
  if (art) {
    return <Image source={art} accessibilityLabel={name} style={{ width: size, height: size }} resizeMode="contain" />;
  }
  return (
    <View
      testID={`social-spot-${spot}`}
      accessible
      accessibilityLabel={name}
      style={[styles.placeholder, { width: size, height: size }]}
    >
      <Text numberOfLines={3} style={styles.name}>
        {name}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  placeholder: {
    borderRadius: radii.lg,
    borderWidth: 1,
    borderStyle: "dashed",
    borderColor: lightTokens.borderStrong,
    backgroundColor: lightTokens.bgSubtle,
    alignItems: "center",
    justifyContent: "center",
    padding: 4,
  },
  name: { ...textStyles.labelSmall, color: lightTokens.textTertiary, textAlign: "center" },
});
