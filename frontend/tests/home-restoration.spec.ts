import { expect, test } from "@playwright/test";
import { expectNoOverflow } from "./fixtures/workspace";

test("home keeps its original sections without a Research menu entry", async ({
  page,
}) => {
  await page.addInitScript(() =>
    localStorage.setItem("retailvision.language", "en"),
  );
  await page.goto("/");
  await expect(
    page.getByRole("heading", { name: /Every shelf/ }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: /A simple flow/ }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: /Your next insight/ }),
  ).toBeVisible();
  await expect(page.locator('a[href="/research"]')).toHaveCount(0);
  await expectNoOverflow(page);
});
