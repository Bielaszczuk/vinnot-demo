/** Translate known domain outcomes without exposing provider/transport details. */
export function eventBookingErrorKey(code: string | undefined, fallback = "events.registerError"): string {
  switch (code) {
    case "INVALID_PHONE_NUMBER": return "contactPhone.invalid";
    case "EVENT_PAYMENTS_UNAVAILABLE": return "eventBooking.paymentsUnavailable";
    case "PAYMENT_PILOT_RESTRICTED":
    case "PAYMENT_CURRENCY_UNSUPPORTED": return "eventBooking.pilotRestricted";
    case "PAYMENT_PROVIDER_VERIFICATION_REQUIRED": return "eventBooking.providerVerification";
    case "PAID_REGISTRATION_REQUIRES_ORGANIZER": return "events.registration.paidRequiresOrganizer";
    case "CANNOT_PUBLISH": return "eventEditor.errors.cannotPublish";
    case "CANNOT_DRAFT": return "eventEditor.errors.cannotDraft";
    case "CANNOT_POSTPONE": return "eventEditor.errors.cannotPostpone";
    case "CANNOT_CANCEL": return "eventEditor.errors.cannotCancel";
    case "CANNOT_COMPLETE": return "eventEditor.errors.cannotComplete";
    default: return fallback;
  }
}

/** Confirming attendance can fail because the hold expired or the registration changed elsewhere. */
export function attendanceConfirmErrorKey(code: string | undefined): { key: string; stale: boolean } {
  switch (code) {
    case "REGISTRATION_HOLD_EXPIRED": return { key: "events.registration.holdExpired", stale: true };
    case "INVALID_REGISTRATION_TRANSITION": return { key: "events.registration.noLongerPending", stale: true };
    default: return { key: "events.attendanceConfirmError", stale: false };
  }
}
