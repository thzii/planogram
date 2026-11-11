import { expect, test } from "@playwright/test";
import type { PlanogramRequest } from "../src/api/planograms";
import { mockWorkspace } from "./fixtures/workspace";

test("builder saves repeated SKU blocks with one-based shelf positions", async ({
  page,
}) => {
  await mockWorkspace(page);
  let saved: PlanogramRequest | undefined;
  await page.route("**/api/planograms", async (route) => {
    if (route.request().method() !== "POST") return route.fallback();
    saved = route.request().postDataJSON() as PlanogramRequest;
    // A rejected write keeps the editor visible so its state can also be verified.
    return route.fulfill({
      status: 409,
      json: { message: "Code already exists" },
    });
  });
  await page.goto("/planograms/create");
  await page.getByLabel(/^Store/).selectOption("store-1");
  await page.getByLabel(/^Code/).fill("  SHELF-NEW  ");
  await page.getByLabel(/^Name/).fill("Repeated coffee");
  await page.getByLabel(/^Valid from/).fill("2026-11-01");
  await page.getByLabel("Product for shelf 1").selectOption("product-1");
  await page.getByRole("button", { name: "Add block", exact: true }).click();
  await page.getByLabel("Quantity for block 1 on shelf 1").fill("3");
  await page.getByRole("button", { name: "Add shelf", exact: true }).click();
  await page.getByLabel("Product for shelf 2").selectOption("product-1");
  await page
    .getByRole("button", { name: "Add block", exact: true })
    .nth(1)
    .click();
  await page
    .getByRole("button", { name: "Create Planogram", exact: true })
    .click();
  await expect.poll(() => saved?.products.length).toBe(2);
  expect(saved).toMatchObject({
    code: "SHELF-NEW",
    status: "DRAFT",
    layout: { rows: 2, columns: 1 },
    products: [
      {
        productId: "product-1",
        expectedRow: 1,
        expectedOrder: 1,
        expectedQuantity: 3,
      },
      {
        productId: "product-1",
        expectedRow: 2,
        expectedOrder: 1,
        expectedQuantity: 1,
      },
    ],
  });
  await expect(page.getByLabel("Quantity for block 1 on shelf 1")).toHaveValue(
    "3",
  );
  await expect(page).toHaveURL(/\/planograms\/create$/);
});
