import { StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { MotionPressable } from "@/presentation/components/ui/MotionPressable";
import { lightTokens, radii, systemColors, wine } from "@/shared/theme/tokens";
import { textStyles, fontFamilies } from "@/shared/theme/typography";
import type { AdminUser } from "@/domain/admin/admin.types";
import { adminUserStatus } from "@/domain/admin/adminUserStatus";
import { NameBadge } from "@/presentation/features/points/NameBadge";
import { Avatar } from "@/presentation/components/ui/Atoms";

const STATUS_BADGES = {
  locked: { color: systemColors.dangerText, bg: systemColors.dangerLight, dot: systemColors.danger },
  disabled: { color: lightTokens.textSecondary, bg: lightTokens.bgSubtle, dot: lightTokens.textDisabled },
  unverified: { color: systemColors.warningText, bg: systemColors.warningLight, dot: systemColors.warning },
  active: { color: systemColors.successText, bg: systemColors.successLight, dot: systemColors.success },
} as const;

function statusBadge(user: AdminUser) {
  const status = adminUserStatus(user);
  return { labelKey: `admin.users.statusLabels.${status}`, ...STATUS_BADGES[status] };
}

export function AdminUserRow({ user, onPress }: { user: AdminUser; onPress: () => void }) {
  const { t, i18n } = useTranslation();
  const badge = statusBadge(user);
  const lastLogin = user.lastLoginAt
    ? new Date(user.lastLoginAt).toLocaleDateString(i18n.resolvedLanguage ?? i18n.language, {
        day: "numeric",
        month: "short",
      })
    : t("admin.users.never");

  return (
    <MotionPressable onPress={onPress} style={rowStyles.card}>
      {/* The photo, or the username's initial when there is none or it fails to load. */}
      <Avatar uri={user.avatarUrl} name={user.username} size={44} style={rowStyles.avatar} />
      <View style={rowStyles.body}>
        <View style={rowStyles.topRow}>
          <View style={rowStyles.nameRow}>
            <Text numberOfLines={1} style={rowStyles.username}>
              {user.username}
            </Text>
            <NameBadge tier={user.badgeTier} />
          </View>
          <View style={[rowStyles.badge, { backgroundColor: badge.bg }]}>
            <View style={[rowStyles.dot, { backgroundColor: badge.dot }]} />
            <Text style={[rowStyles.badgeText, { color: badge.color }]}>{t(badge.labelKey)}</Text>
          </View>
        </View>
        <Text numberOfLines={1} style={rowStyles.email}>
          {user.email}
        </Text>
        <View style={rowStyles.metaRow}>
          <Text style={rowStyles.roles}>
            {user.roles
              .slice(0, 2)
              .map((role) => t(`roles.${role}`, { defaultValue: role }))
              .join(", ")}
          </Text>
          <Text style={rowStyles.sep}>·</Text>
          <Text style={rowStyles.lastLogin}>{lastLogin}</Text>
          <Text style={rowStyles.sep}>·</Text>
          <Text style={rowStyles.lastLogin}>{t("points.pointsCount", { count: user.points })}</Text>
        </View>
      </View>
    </MotionPressable>
  );
}

const rowStyles = StyleSheet.create({
  card: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    backgroundColor: lightTokens.surfaceDefault,
    borderRadius: radii.md,
    borderWidth: 1,
    borderColor: lightTokens.borderDefault,
    paddingHorizontal: 14,
    paddingVertical: 12,
  },
  avatar: { backgroundColor: wine[50], borderWidth: 1, borderColor: wine[200] },
  body: { flex: 1, gap: 2 },
  topRow: { flexDirection: "row", alignItems: "center", gap: 8 },
  nameRow: { flex: 1, flexDirection: "row", alignItems: "center", gap: 5 },
  username: { flexShrink: 1, ...textStyles.titleSmall, color: lightTokens.textPrimary },
  badge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 100,
  },
  dot: { width: 6, height: 6, borderRadius: 3 },
  badgeText: { ...textStyles.caption, fontFamily: fontFamilies.semibold },
  email: { ...textStyles.caption, color: lightTokens.textTertiary },
  metaRow: { flexDirection: "row", alignItems: "center", gap: 5 },
  roles: { ...textStyles.caption, color: lightTokens.textDisabled },
  sep: { ...textStyles.caption, color: lightTokens.textDisabled },
  lastLogin: { ...textStyles.caption, color: lightTokens.textDisabled },
});
