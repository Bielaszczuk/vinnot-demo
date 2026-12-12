const USER_ID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Account ids are UUIDs; anything else in a profile link can never name an account. */
export function isUserId(value: unknown): value is string {
  return typeof value === "string" && USER_ID.test(value);
}
