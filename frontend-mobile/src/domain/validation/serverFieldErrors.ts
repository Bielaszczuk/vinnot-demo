/**
 * Backend validation payloads name the rejected fields: `details: [{ field, message }]`
 * (400 `E1001` and 400 `INVALID_REQUEST`), or a map of messages in older payloads.
 * Each named field gets a translation key; the server's English text never reaches the UI.
 */
export const SERVER_FIELD_INVALID = "validation.server.fieldInvalid";

export function serverFieldErrors(details: unknown): Record<string, string[]> {
  const fields = Array.isArray(details)
    ? details.flatMap((item) =>
        typeof item === "object" && item !== null && typeof (item as { field?: unknown }).field === "string"
          ? [(item as { field: string }).field]
          : [],
      )
    : typeof details === "object" && details !== null
      ? Object.keys(details)
      : [];
  return Object.fromEntries(
    fields.filter((field) => field.trim().length > 0).map((field) => [field, [SERVER_FIELD_INVALID]]),
  );
}
