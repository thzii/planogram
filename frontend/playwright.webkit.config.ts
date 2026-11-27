import { defineConfig } from "@playwright/test";
import base from "./playwright.config";
export default defineConfig({
  ...base,
  testMatch: "reveal-alignment.spec.ts",
  projects: [
    {
      name: "safari",
      use: { browserName: "webkit", viewport: { width: 1470, height: 900 } },
    },
  ],
});
