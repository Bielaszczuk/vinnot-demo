/**
 * What an administrator reads about an account: its status and why it was suspended.
 * The backend stores the suspension reason as `CODE` or `CODE: detail` (BanUserCommandHandler).
 */
import type { AdminUser } from "./admin.types";
import { isSuspensionReason, type SuspensionReason } from "./suspensionReason";

export type AdminUserStatus = "locked" | "disabled" | "unverified" | "active";

/** A suspension wins over a disabled account; an enabled account still waiting for its email is not "active". */
export function adminUserStatus(user: Pick<AdminUser, "locked" | "enabled" | "emailVerified">): AdminUserStatus {
  if (user.locked) return "locked";
  if (!user.enabled) return "disabled";
  if (user.emailVerified === false) return "unverified";
  return "active";
}

export interface AdminSuspensionReason {
  /** A known reason code, translated on display; null when the stored text has none. */
  code: SuspensionReason | null;
  /** The administrator's detail, or the whole stored text when it carries no known code. */
  detail: string | null;
}

export function parseSuspensionReason(lockReason: string | null | undefined): AdminSuspensionReason | null {
  const text = lockReason?.trim();
  if (!text) return null;
  const separator = text.indexOf(":");
  const head = (separator >= 0 ? text.slice(0, separator) : text).trim();
  if (!isSuspensionReason(head)) return { code: null, detail: text };
  const detail = separator >= 0 ? text.slice(separator + 1).trim() : "";
  return { code: head, detail: detail || null };
}
