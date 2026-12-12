import { describe, expect, it } from "@jest/globals";
import { SERVER_FIELD_INVALID, serverFieldErrors } from "./serverFieldErrors";

describe("serverFieldErrors", () => {
  it("names every field of the backend details list with a translatable key", () => {
    expect(
      serverFieldErrors([
        { field: "username", message: "Username must be between 3 and 40 characters" },
        { field: "email", message: "must be a well-formed email address" },
        { field: "email", message: "duplicate entry for the same field" },
      ]),
    ).toEqual({ username: [SERVER_FIELD_INVALID], email: [SERVER_FIELD_INVALID] });
  });

  it("still reads the legacy map payload", () => {
    expect(serverFieldErrors({ email: ["taken"] })).toEqual({ email: [SERVER_FIELD_INVALID] });
  });

  it("ignores entries without a field and payloads without details", () => {
    expect(serverFieldErrors([{ message: "no field" }, null, "text", { field: " " }])).toEqual({});
    expect(serverFieldErrors(null)).toEqual({});
    expect(serverFieldErrors(undefined)).toEqual({});
    expect(serverFieldErrors("Validation failed")).toEqual({});
  });
});
