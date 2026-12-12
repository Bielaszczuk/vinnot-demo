/**
 * Decision on a wine submission: react-hook-form with the domain validator, preset reasons,
 * one save at a time and backend error codes translated into messages.
 */
import { useCallback, useRef } from "react";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import type {
  AdminWineSubmissionDecision,
  AdminWineSubmissionDecisionInput,
} from "@/domain/admin/admin.types";
import { adminFormErrorKey } from "@/domain/admin/adminFormError";
import {
  defaultSubmissionReason,
  emptySubmissionDecisionDraft,
  toSubmissionDecisionPayload,
  validateSubmissionDecision,
  type SubmissionDecisionDraft,
} from "@/domain/admin/adminSubmissionCatalog";
import { submissionDecisionReasons, type SubmissionReason } from "@/domain/admin/moderationReasons";
import { domainResolver, useGuardedSubmit } from "@/presentation/hooks/forms";
import { useToast } from "@/presentation/providers/ToastProvider";
import {
  getMutationErrorCode,
  getMutationFieldErrors,
  useOperationMutation,
} from "@/presentation/store/mutationAdapter";

export function useSubmissionDecisionForm({
  submissionId,
  hasPhoto = true,
  onDecided,
}: {
  submissionId: string | null;
  /** False once the detail shows no label photo: the presets about the photo are left out. */
  hasPhoto?: boolean;
  onDecided: () => void;
}) {
  const { t } = useTranslation();
  const { showSuccess, showError } = useToast();
  const mutation = useOperationMutation<
    void,
    { id: string; payload: AdminWineSubmissionDecisionInput }
  >((params) => ({ key: "admin.submission.decide", params }));
  const form = useForm<SubmissionDecisionDraft>({
    defaultValues: emptySubmissionDecisionDraft(),
    shouldFocusError: false,
    resolver: domainResolver(validateSubmissionDecision, (code) => t(`admin.submissions.validation.${code}`)),
  });
  const { guard, pending, isInFlight } = useGuardedSubmit();
  const saving = pending || mutation.isPending || form.formState.isSubmitting;

  const reasonLabel = useCallback((code: string) => t(`admin.submissions.reasons.${code}`), [t]);

  const { reset: resetForm } = form;
  const reset = useCallback(() => resetForm(emptySubmissionDecisionDraft("APPROVE_NEW", hasPhoto)), [resetForm, hasPhoto]);

  const reasons = (decision: AdminWineSubmissionDecision) => submissionDecisionReasons(decision, hasPhoto);
  // The detail arrives after the sheet opens: a preset about a photo that is not there reads
  // (and is sent) as the first preset that fits.
  const effectiveReason = (decision: AdminWineSubmissionDecision, reasonCode: SubmissionReason) =>
    reasons(decision).includes(reasonCode) ? reasonCode : defaultSubmissionReason(decision, hasPhoto);

  const chooseDecision = (decision: AdminWineSubmissionDecision) => {
    if (saving) return;
    form.setValue("decision", decision);
    form.setValue("reasonCode", defaultSubmissionReason(decision, hasPhoto));
    form.setValue("reasonNote", "");
    form.clearErrors();
  };

  const save = (values: SubmissionDecisionDraft) =>
    guard(async () => {
      if (!submissionId) return;
      const draft = { ...values, reasonCode: effectiveReason(values.decision, values.reasonCode) };
      try {
        await mutation.mutateAsync({ id: submissionId, payload: toSubmissionDecisionPayload(draft) });
        showSuccess(t("admin.submissions.decisionSaved"));
        onDecided();
      } catch (error) {
        // A reason the backend refuses (400 E1001 on `reasonCode`) points at the reason picker.
        if ("reasonCode" in getMutationFieldErrors(error)) {
          const message = t("admin.submissions.validation.reasonInvalid");
          form.setError("reasonCode", { type: "server", message });
          showError(message);
          return;
        }
        showError(t(adminFormErrorKey(getMutationErrorCode(error), "admin.submissions.decisionError")));
      }
    });

  // Validation runs before the guard: this lock also covers it, so a second tap or a close
  // in the same frame never slips through.
  const submitting = useRef(false);
  const busy = () => submitting.current || isInFlight() || mutation.isPending;
  const submit = async () => {
    if (!submissionId || busy()) return;
    submitting.current = true;
    try {
      await form.handleSubmit(save)();
    } finally {
      submitting.current = false;
    }
  };

  return {
    form,
    reset,
    chooseDecision,
    reasons,
    effectiveReason,
    reasonLabel,
    submit,
    saving,
    isInFlight: busy,
  };
}

export type SubmissionDecisionForm = ReturnType<typeof useSubmissionDecisionForm>;
