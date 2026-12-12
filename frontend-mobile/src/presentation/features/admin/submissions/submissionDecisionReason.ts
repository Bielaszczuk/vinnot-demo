import { submissionReasonText } from "../../wine/submissionReason";

type Translate = (key: string, options?: { defaultValue?: string }) => string;

/**
 * The reason a moderator gave, translated from its preset code; with OTHER (or a decision
 * saved before the codes) the stored text is the moderator's own words. Automatic review
 * reasons keep their own translation.
 */
export function adminSubmissionReasonText(
  t: Translate,
  submission: { decisionReasonCode: string | null; reasonCode: string | null; reviewReason: string | null },
): string | null {
  const code = submission.decisionReasonCode;
  if (code && code !== "OTHER") {
    return t(`admin.submissions.reasons.${code}`, { defaultValue: submission.reviewReason ?? "" }) || null;
  }
  return submissionReasonText(t, submission);
}
