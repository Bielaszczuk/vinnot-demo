import { isUserId } from "./userId";

it.each(["11111111-2222-3333-4444-555555555555", "AAAAAAAA-2222-3333-4444-555555555555"])("accepts the UUID %s", (value) => {
  expect(isUserId(value)).toBe(true);
});

it.each([undefined, 42, "", "ana", "u-1", "11111111-2222-3333-4444-55555555555", "11111111-2222-3333-4444-555555555555/followers"])(
  "rejects %p",
  (value) => {
    expect(isUserId(value)).toBe(false);
  },
);
