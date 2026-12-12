import type { AxiosResponse, InternalAxiosRequestConfig } from "axios";
import { configureHttpLanguage, http } from "./http";

const originalAdapter = http.defaults.adapter;
const sent: (string | undefined)[] = [];
beforeEach(() => {
  sent.length = 0;
  http.defaults.adapter = async (config: InternalAxiosRequestConfig): Promise<AxiosResponse> => {
    sent.push(config.headers.get("Accept-Language") as string | undefined);
    return { config, data: {}, status: 200, statusText: "OK", headers: {} };
  };
});
afterEach(() => {
  http.defaults.adapter = originalAdapter;
});

it("sends the current app language on every request and follows a language switch", async () => {
  let language = "es";
  configureHttpLanguage(() => language);
  await http.get("/wines");
  await http.post("/community/reports", {});
  language = "en";
  await http.get("/wines");
  expect(sent).toEqual(["es", "es", "en"]);
});

it("keeps a language a request sets explicitly", async () => {
  configureHttpLanguage(() => "es");
  await http.get("/legal/terms", { headers: { "Accept-Language": "en" } });
  expect(sent).toEqual(["en"]);
});
