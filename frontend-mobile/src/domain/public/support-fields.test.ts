import { supportMessageFieldErrors } from "./support";

const valid = { name: "Ana", email: "ana@example.org", subject: "support", message: "Help" };

it("names each field that keeps a message from being sent", () => {
  expect(supportMessageFieldErrors(valid)).toEqual([]);
  expect(supportMessageFieldErrors({ ...valid, name: " ", email: "ana@", message: "" })).toEqual(["name", "email", "message"]);
  expect(supportMessageFieldErrors({ ...valid, email: "not-an-email" })).toEqual(["email"]);
});
