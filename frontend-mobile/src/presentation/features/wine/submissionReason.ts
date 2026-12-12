type Translate = (key: string, options?: { defaultValue?: string }) => string;

/**
 * Text for a submission's review reason: a moderator's preset decision reason translated with the
 * same labels the moderator picked from, the translated automatic reason when the backend sent a
 * code, and the moderator's own words for "Other" and older decisions. An unknown code falls back
 * to the stored text.
 */
export function submissionReasonText(
  t: Translate,
  submission: { reasonCode: string | null; decisionReasonCode?: string | null; reviewReason: string | null },
): string | null {
  const decision = submission.decisionReasonCode;
  if (decision && decision !== "OTHER") {
    return t(`admin.submissions.reasons.${decision}`, { defaultValue: submission.reviewReason ?? "" }) || null;
  }
  if (decision === "OTHER") return submission.reviewReason;
  if (submission.reasonCode) {
    return t(`submissionReasons.${submission.reasonCode}`, { defaultValue: submission.reviewReason ?? "" }) || null;
  }
  return submission.reviewReason;
}
