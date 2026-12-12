import { eventManagementErrorKey, insecureLinkFields } from "./eventManagementError";

it("explains that a completed or cancelled event keeps its status", () => {
  for (const code of ["CANNOT_PUBLISH", "CANNOT_DRAFT", "CANNOT_POSTPONE"])
    expect(eventManagementErrorKey(code, "partner.saveError")).toBe("eventEditor.errors.finalStatus");
  expect(eventManagementErrorKey("CANNOT_CANCEL", "partner.deleteError")).toBe("eventEditor.errors.cannotCancel");
});

it("explains that only a published, sold-out or postponed event can be completed", () => {
  expect(eventManagementErrorKey("CANNOT_COMPLETE", "partner.saveError")).toBe("eventEditor.errors.cannotComplete");
});

it("names the link and registration refusals", () => {
  expect(eventManagementErrorKey("EVENT_URL_NOT_HTTPS", "x")).toBe("eventEditor.errors.urlNotHttps");
  expect(eventManagementErrorKey("EVENT_IMAGE_HOST_NOT_ALLOWED", "x")).toBe("eventEditor.errors.imageHostNotAllowed");
  expect(eventManagementErrorKey("INVALID_REGISTRATION_TRANSITION", "x")).toBe("events.registrationManager.transitionError");
});

it("keeps the booking codes and the fallback", () => {
  expect(eventManagementErrorKey("INVALID_PHONE_NUMBER", "x")).toBe("contactPhone.invalid");
  expect(eventManagementErrorKey(undefined, "partner.saveError")).toBe("partner.saveError");
});

it("highlights only the filled links that are not https", () => {
  expect(insecureLinkFields("EVENT_URL_NOT_HTTPS", { websiteUrl: "http://a.com", paymentQrUrl: "https://b.com", imageUrl: "" }))
    .toEqual(["websiteUrl"]);
  expect(insecureLinkFields("CANNOT_DRAFT", { websiteUrl: "http://a.com" })).toEqual([]);
});
