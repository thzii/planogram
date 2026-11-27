import { expect, test } from "@playwright/test";
import { expectNoOverflow, mockWorkspace } from "./fixtures/workspace";

test("inspection metadata stays out of the summary and opens with the keyboard", async ({
  page,
}) => {
  await mockWorkspace(page);
  await page.goto("/results/session-review");
  await expect(
    page.getByRole("region", { name: "Score summary" }),
  ).toBeVisible();
  const snapshot = page.getByText(/Snapshot:/);
  await expect(snapshot).not.toBeVisible();
  await expect(
    page.getByText("Session: session-review", { exact: true }),
  ).not.toBeVisible();
  const trigger = page
    .locator("summary")
    .filter({ hasText: /^Inspection details$/ });
  await trigger.focus();
  await page.keyboard.press("Enter");
  await expect(snapshot).toBeVisible();
  await expect(
    page.getByText("Session: session-review", { exact: true }),
  ).toBeVisible();
  await page.keyboard.press("Enter");
  await expect(snapshot).not.toBeVisible();
  await expectNoOverflow(page);
});

test("planogram opens with its layout and keeps the repeated product table optional", async ({
  page,
}) => {
  await mockWorkspace(page);
  await page.goto("/planograms/plan-1");
  await expect(
    page.getByRole("heading", { name: "Beverage display", exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("table")).not.toBeVisible();
  await page
    .locator("summary")
    .filter({ hasText: /^Product list$/ })
    .click();
  await expect(page.getByRole("table")).toBeVisible();
  await expectNoOverflow(page);
});
