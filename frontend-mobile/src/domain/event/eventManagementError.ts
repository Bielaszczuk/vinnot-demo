import { eventBookingErrorKey } from "./eventBookingError";

/** Translation key for an organizer action that the server refused, by its error code. */
export function eventManagementErrorKey(code: string | undefined, fallback: string): string {
  switch (code) {
    case "CANNOT_PUBLISH":
    case "CANNOT_DRAFT":
    case "CANNOT_POSTPONE":
      return "eventEditor.errors.finalStatus";
    case "CANNOT_COMPLETE":
      return "eventEditor.errors.cannotComplete";
    case "CANNOT_CANCEL":
      return "eventEditor.errors.cannotCancel";
    case "EVENT_URL_NOT_HTTPS":
      return "eventEditor.errors.urlNotHttps";
    case "EVENT_IMAGE_HOST_NOT_ALLOWED":
      return "eventEditor.errors.imageHostNotAllowed";
    case "INVALID_REGISTRATION_TRANSITION":
      return "events.registrationManager.transitionError";
    default:
      return eventBookingErrorKey(code, fallback);
  }
}

/** Link fields to highlight when the server refuses a non-https link (it does not say which one). */
export function insecureLinkFields<T extends string>(
  code: string | undefined,
  links: Partial<Record<T, string | null>>,
): T[] {
  if (code !== "EVENT_URL_NOT_HTTPS") return [];
  return (Object.keys(links) as T[]).filter((field) => {
    const value = links[field]?.trim();
    return !!value && !/^https:\/\//i.test(value);
  });
}
