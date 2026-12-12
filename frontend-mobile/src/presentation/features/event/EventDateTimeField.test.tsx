import { fireEvent, render, screen } from "@testing-library/react-native";
import { EventDateTimeField } from "./EventDateTimeField";

jest.mock("react-i18next", () => ({
  useTranslation: () => ({
    t: (key: string, options?: { label?: string }) => (options?.label ? `${key}:${options.label}` : key),
    i18n: { language: "en" },
  }),
}));
jest.mock("@/presentation/components/ui/MotionPressable", () => ({
  MotionPressable: jest.requireActual("react-native").Pressable,
}));
jest.mock("@react-native-community/datetimepicker", () => {
  const { Text } = jest.requireActual("react-native");
  return { __esModule: true, default: ({ mode }: { mode: string }) => <Text>{`picker-${mode}`}</Text> };
});

it("shows an empty optional deadline as not set instead of a date that would not be saved", () => {
  const onChange = jest.fn();
  render(<EventDateTimeField label="Deadline" value="" onChange={onChange} optional defaultValue="2027-02-10T18:00" />);
  expect(screen.queryByText("picker-date")).toBeNull();
  expect(screen.getByText("eventDateTime.notSet")).toBeTruthy();
  fireEvent.press(screen.getByLabelText("eventDateTime.setLabel:Deadline"));
  expect(onChange).toHaveBeenCalledWith("2027-02-10T18:00");
});

it("keeps the date and time pickers for a required date and for a set deadline", () => {
  const { rerender } = render(<EventDateTimeField label="Start" value="" onChange={jest.fn()} />);
  expect(screen.queryByText("eventDateTime.notSet")).toBeNull();
  rerender(<EventDateTimeField label="Deadline" value="2027-02-10T18:00" onChange={jest.fn()} optional />);
  expect(screen.queryByText("eventDateTime.notSet")).toBeNull();
  expect(screen.getByLabelText("eventDateTime.clear:Deadline")).toBeTruthy();
});
