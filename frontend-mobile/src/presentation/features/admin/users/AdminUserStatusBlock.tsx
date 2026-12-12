import { StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { ShieldCheck } from "lucide-react-native";
import type { AdminUser } from "@/domain/admin/admin.types";
import { adminUserStatus, parseSuspensionReason } from "@/domain/admin/adminUserStatus";
import { editorial, lightTokens } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

/** The account status, whether the email is confirmed and, when suspended, why. */
export function AdminUserStatusBlock({ user }: { user: AdminUser }) {
  const { t } = useTranslation();
  const status = adminUserStatus(user);
  const suspension = user.locked ? parseSuspensionReason(user.lockReason) : null;
  return (
    <View style={styles.block}>
      <View style={styles.header}>
        <ShieldCheck size={16} color={editorial.brand} />
        <Text style={styles.title}>{t("admin.users.accountStatus")}</Text>
      </View>
      <Text style={styles.value}>{t(`admin.users.statusLabels.${status}`)}</Text>
      <Text style={styles.detail}>
        {t(user.emailVerified === false ? "admin.users.emailVerifiedNo" : "admin.users.emailVerifiedYes")}
      </Text>
      {suspension && (
        <View style={styles.reason}>
          <Text style={styles.label}>{t("admin.users.suspensionReason")}</Text>
          {suspension.code && <Text style={styles.value}>{t(`admin.users.banReasons.${suspension.code}`)}</Text>}
          {suspension.detail && <Text selectable style={styles.detail}>{suspension.detail}</Text>}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  block: { gap: 6 },
  header: { flexDirection: "row", alignItems: "center", gap: 8 },
  title: { ...textStyles.titleSmall, color: lightTokens.textPrimary },
  label: { ...textStyles.caption, color: lightTokens.textTertiary },
  value: { ...textStyles.bodyMedium, color: lightTokens.textPrimary },
  detail: { ...textStyles.bodySmall, color: lightTokens.textSecondary },
  reason: { gap: 2, marginTop: 4 },
});
