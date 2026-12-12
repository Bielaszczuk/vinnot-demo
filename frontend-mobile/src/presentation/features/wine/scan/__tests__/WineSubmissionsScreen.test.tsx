import { render, screen } from "@testing-library/react-native";
import { createInstance } from "i18next";
import { I18nextProvider, initReactI18next } from "react-i18next";
import en from "@/shared/i18n/locales/en-US.json";
import es from "@/shared/i18n/locales/es-AR.json";
import { Image } from "expo-image";
import { WineSubmissionsScreen } from "../WineSubmissionsScreen";
import { illustrations } from "@/shared/illustrations";

let mockItems: unknown[] = [];
let mockQueryError: unknown = null;
jest.mock("@/presentation/hooks/queries/wine/useWines", () => ({
  useMyWineSubmissions: () => ({
    data: { items: mockItems }, isLoading: false, isError: !!mockQueryError, error: mockQueryError, refetch: jest.fn(),
  }),
}));
jest.mock("expo-router", () => ({ useRouter: () => ({ push: jest.fn() }) }));
jest.mock("react-native-safe-area-context", () => ({ useSafeAreaInsets: () => ({ top: 0, bottom: 0 }) }));
jest.mock("@/presentation/components/ui/BackButton", () => ({ BackButton: () => null }));

const base = {
  id: "s1", wineName: "Reserva", wineryName: "Bodega", status: "NEEDS_REVIEW", grapes: [],
  createdAt: new Date(2026, 0, 1), updatedAt: new Date(2026, 0, 1), reviewedAt: null,
  matchedWineId: null, createdWineId: null, decisionReasonCode: null,
};

async function renderScreen(lng: "es-AR" | "en-US") {
  const i18n = createInstance();
  await i18n.use(initReactI18next).init({
    lng,
    fallbackLng: false,
    resources: { "en-US": { translation: en }, "es-AR": { translation: es } },
    interpolation: { escapeValue: false },
  });
  render(
    <I18nextProvider i18n={i18n}>
      <WineSubmissionsScreen />
    </I18nextProvider>,
  );
}

it("explains an automatic review in the user's language, not the stored English text", async () => {
  mockItems = [{ ...base, reasonCode: "MODERATION_UNAVAILABLE", reviewReason: "Content moderation was unavailable" }];
  await renderScreen("es-AR");
  expect(screen.getByText("La revisión automática de contenido no estaba disponible.")).toBeTruthy();
  expect(screen.queryByText("Content moderation was unavailable")).toBeNull();
});

it("keeps a moderator's own reason as written", async () => {
  mockItems = [{ ...base, reasonCode: null, reviewReason: "La foto está borrosa" }];
  await renderScreen("en-US");
  expect(screen.getByText("La foto está borrosa")).toBeTruthy();
});

it("draws a failed history load with the illustration of the failure", async () => {
  mockItems = [];
  mockQueryError = { code: "NETWORK_ERROR" };
  await renderScreen("en-US");
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.offline);
  mockQueryError = null;
});

it.each([
  ["es-AR", "La foto de la etiqueta no se lee bien"],
  ["en-US", "The label photo is hard to read"],
] as const)("shows a moderator's preset decision reason translated (%s)", async (lng, label) => {
  mockItems = [{ ...base, status: "REJECTED", reasonCode: null, decisionReasonCode: "LABEL_UNREADABLE", reviewReason: "Label unreadable" }];
  await renderScreen(lng);
  expect(screen.getByText(label)).toBeTruthy();
  expect(screen.queryByText("Label unreadable")).toBeNull();
});

it("shows the moderator's own text for Other and for a legacy submission without a code", async () => {
  mockItems = [
    { ...base, id: "s-other", status: "REJECTED", reasonCode: null, decisionReasonCode: "OTHER", reviewReason: "Foto de otra botella" },
    { ...base, id: "s-legacy", status: "REJECTED", reasonCode: null, decisionReasonCode: null, reviewReason: "Texto anterior" },
  ];
  await renderScreen("en-US");
  expect(screen.getByText("Foto de otra botella")).toBeTruthy();
  expect(screen.getByText("Texto anterior")).toBeTruthy();
});
