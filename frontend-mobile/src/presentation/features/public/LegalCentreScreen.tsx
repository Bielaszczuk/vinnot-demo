import { PublicHero } from "./PublicHero";
import { ScrollView, StyleSheet, Text, View } from "react-native";
import { Link, type Href } from "expo-router";
import { useTranslation } from "react-i18next";
import { PublicHeader } from "./PublicHeader";
import {
  publicPages,
  publicContact,
  publicLocale,
  publicPagePath,
} from "@/domain/public/public-content";
import { lightTokens, editorial, radii } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

export function LegalCentreScreen() {
  const { t, i18n } = useTranslation();
  const locale = publicLocale(i18n.language);
  const categories = [
    { key: "terms", title: t("publicScreens.legal.categories.terms") },
    { key: "platform", title: t("publicScreens.legal.categories.platform") },
    { key: "privacy", title: t("publicScreens.legal.categories.privacy") },
  ];
  return (
    <View style={styles.screen}>
      <PublicHeader title={t("publicScreens.legal.title")} />
      <ScrollView contentContainerStyle={styles.content}>
        <PublicHero eyebrow={t("publicScreens.legal.eyebrow")} title={t("publicScreens.legal.heroTitle")} summary={t("publicScreens.legal.summary")} />
        {categories.map(category => <View key={category.key} style={styles.group}>
          <Text accessibilityRole="header" style={styles.heading}>{category.title}</Text>
          {publicPages.filter(page => page.category === category.key).map((page) => (
            <Link key={page.slug} href={publicPagePath(page.slug) as Href} style={styles.card}>
              <Text style={styles.link}>{page.title[locale]}</Text>
              {"\n\n"}
              <Text style={styles.body}>{page.summary[locale]}</Text>
            </Link>
          ))}
        </View>)}
        <View style={styles.card}>
          <Text style={styles.heading}>{t("publicScreens.legal.operator")}</Text>
          <Text style={styles.body}>
            {publicContact.operator} · {publicContact.country}
          </Text>
          <Link href={`mailto:${publicContact.email}`} style={styles.link}>
            {publicContact.email}
          </Link>
        </View>
        <Link href="/help" style={styles.link}>
          {t("publicScreens.legal.help")}
        </Link>
        <Link href="/contact" style={styles.link}>
          {t("publicScreens.legal.contact")}
        </Link>
        <Link href="/about" style={styles.link}>
          {t("publicScreens.legal.about")}
        </Link>
      </ScrollView>
    </View>
  );
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: lightTokens.bgBase },
  content: {
    padding: 24,
    paddingBottom: 48,
    gap: 20,
    width: "100%",
    maxWidth: 760,
    alignSelf: "center",
  },
  title: { ...textStyles.headingLarge, color: lightTokens.textPrimary },
  heading: { ...textStyles.headingSmall, color: lightTokens.textPrimary },
  group: { gap: 16, borderTopWidth: 1, borderTopColor: lightTokens.borderDefault, paddingTop: 24, marginTop: 10 },
  body: { ...textStyles.bodyMedium, color: lightTokens.textSecondary },
  link: { ...textStyles.bodyMedium, color: editorial.brand },
  card: {
    padding: 22,
    borderRadius: radii["2xl"],
    backgroundColor: lightTokens.surfaceDefault,
    borderWidth: 1,
    borderColor: lightTokens.borderDefault,
  },
});
