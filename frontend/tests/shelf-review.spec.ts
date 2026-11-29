import { expect, test, type Page } from "@playwright/test";
import { mockWorkspace, expectNoOverflow } from "./fixtures/workspace";
import type { AnalyzeRequest } from "../src/api/inspections";

async function setup(page: Page) {
  await mockWorkspace(page);
  await page.route("**/api/planograms?*", (route) =>
    route.fulfill({
      json: [
        {
          planogramId: "plan-1",
          name: "Shelf review",
          code: "SHELF",
          storeId: "store-1",
          status: "ACTIVE",
          validFrom: "2026-01-01",
          validTo: "2099-01-01",
          layout: { rows: 3, columns: 2 },
          products: [],
        },
      ],
    }),
  );
  await page.goto("/analyze");
}

async function shelfImage(
  page: Page,
  rails: boolean,
  productsOnly = false,
  thickness = 5,
) {
  const url = await page.evaluate(
    ({ withRails, withProducts, railThickness }) => {
      const canvas = document.createElement("canvas");
      canvas.width = 900;
      canvas.height = 600;
      const ctx = canvas.getContext("2d")!;
      ctx.fillStyle = "#eee";
      ctx.fillRect(0, 0, 900, 600);
      if (withProducts) {
        for (let row = 0; row < 3; row++)
          for (let col = 0; col < 9; col++) {
            ctx.fillStyle = col % 2 ? "#cc5544" : "#55aa88";
            ctx.fillRect(col * 100 + 10, row * 200 + 30, 70, 140);
          }
      }
      if (withRails) {
        ctx.fillStyle = "#111";
        ctx.fillRect(0, 198, 900, railThickness);
        ctx.fillRect(0, 398, 900, railThickness);
      }
      return canvas.toDataURL("image/png");
    },
    {
      withRails: rails,
      withProducts: rails || productsOnly,
      railThickness: thickness,
    },
  );
  return {
    name: "shelf.png",
    mimeType: "image/png",
    buffer: Buffer.from(url.split(",")[1], "base64"),
  };
}

test("real automatic proposals can be dragged, added, deleted and confirmed", async ({
  page,
}) => {
  await setup(page);
  let submitted: AnalyzeRequest | undefined;
  await page.route("**/api/media/upload", (route) =>
    route.fulfill({
      json: { fileUrl: "/api/media/files/org-1/inspections/shelf.png" },
    }),
  );
  await page.route("**/api/inspections/analyze", (route) => {
    submitted = route.request().postDataJSON();
    return route.fulfill({
      status: 409,
      json: { message: "Keep review visible" },
    });
  });
  await page
    .locator('input[type="file"]')
    .setInputFiles(await shelfImage(page, true));
  await expect(
    page.getByText("3 shelves in the selected zone", { exact: true }),
  ).toBeVisible({ timeout: 40000 });
  const endpoint = page.getByRole("slider", {
    name: "Divider 1 left endpoint",
    exact: true,
  });
  const box = await endpoint.boundingBox();
  expect(box).toBeTruthy();
  if (box) {
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    await page.mouse.down();
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2 + 12);
    await page.mouse.up();
  }
  await expect(endpoint).not.toHaveAttribute("aria-valuenow", "33");
  await page.getByRole("button", { name: "Add divider", exact: true }).click();
  await expect(
    page.getByText("4 shelves in the selected zone", { exact: true }),
  ).toBeVisible();
  await page
    .getByRole("button", { name: "Delete selected divider", exact: true })
    .click();
  await expect(
    page.getByText("3 shelves in the selected zone", { exact: true }),
  ).toBeVisible();
  await page
    .getByLabel("Full shelf shown; all products are clear and unobstructed.")
    .check();
  await page.getByRole("button", { name: "Add divider", exact: true }).click();
  await expect(
    page.getByLabel(
      "Full shelf shown; all products are clear and unobstructed.",
    ),
  ).not.toBeChecked();
  await page
    .getByRole("button", { name: "Delete selected divider", exact: true })
    .click();
  await page
    .getByLabel("Full shelf shown; all products are clear and unobstructed.")
    .check();
  await page
    .getByRole("button", { name: "Confirm and analyze", exact: true })
    .click();
  await expect.poll(() => submitted?.shelfGeometry?.confirmed).toBe(true);
  expect(submitted?.shelfGeometry?.dividers).toHaveLength(2);
  expect(submitted?.shelfGeometry?.imageWidth).toBe(900);
  expect(submitted?.shelfGeometry?.dividers[0].leftY).not.toBe(
    submitted?.shelfGeometry?.dividers[0].rightY,
  );
  await expectNoOverflow(page);
});

test("no detected lines allows manual shelves and zone edits without inventing expected rows", async ({
  page,
}) => {
  await setup(page);
  await page
    .locator('input[type="file"]')
    .setInputFiles(await shelfImage(page, false));
  await expect(
    page.getByText("1 shelves in the selected zone", { exact: true }),
  ).toBeVisible({ timeout: 40000 });
  await expect(page.getByRole("slider")).toHaveCount(0);
  await page.getByRole("button", { name: "Add divider", exact: true }).click();
  await page.getByRole("button", { name: "Add divider", exact: true }).click();
  await page
    .getByText("Adjust zone and divider positions", { exact: true })
    .click();
  await page.getByLabel("Zone left (%)", { exact: true }).fill("10");
  await page.getByLabel("Zone right (%)", { exact: true }).fill("90");
  const endpoint = page.getByRole("slider", {
    name: "Divider 1 left endpoint",
    exact: true,
  });
  await endpoint.focus();
  await endpoint.press("ArrowDown");
  await expect(
    page.getByText("3 shelves in the selected zone", { exact: true }),
  ).toBeVisible();
  await expectNoOverflow(page);
  await page.getByRole("button", { name: "Remove", exact: true }).click();
  await expect(page.getByRole("slider")).toHaveCount(0);
  await expect(
    page.getByRole("button", { name: "Confirm and analyze", exact: true }),
  ).toBeDisabled();
});

test("Vietnamese shelf review shows translated controls without overflow", async ({
  page,
}) => {
  await page.addInitScript(() =>
    localStorage.setItem("retailvision.language", "vi"),
  );
  await setup(page);
  await page
    .locator('input[type="file"]')
    .setInputFiles(await shelfImage(page, false));
  await expect(
    page.getByText("1 tầng kệ trong vùng đã chọn", { exact: true }),
  ).toBeVisible({ timeout: 40000 });
  await expect(
    page.getByRole("button", { name: "Thêm đường chia", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Xác nhận và phân tích", exact: true }),
  ).toBeVisible();
  await expectNoOverflow(page);
});

test("aligned package edges do not become shelf dividers", async ({ page }) => {
  await setup(page);
  await page
    .locator('input[type="file"]')
    .setInputFiles(await shelfImage(page, false, true));
  await expect(
    page.getByText("1 shelves in the selected zone", { exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("slider")).toHaveCount(0);
  await expect(
    page.getByRole("button", { name: "Add divider", exact: true }),
  ).toBeEnabled();
});

test("cereal shelf proposes one divider per physical rail", async ({
  page,
}) => {
  await setup(page);
  await page
    .locator('input[type="file"]')
    .setInputFiles(
      "../demo-images/ms-cereal-shelf/01-anh-ke/ms-cereal-shelf.png",
    );
  await expect(
    page.getByText(
      "Suggested dividers: check every shelf, then confirm to analyze.",
      { exact: true },
    ),
  ).toBeVisible({ timeout: 20000 });
  expect(await page.getByRole("slider").count()).toBe(6);
  for (const [index, expected] of [23, 47, 76].entries()) {
    const slider = page.getByRole("slider", {
      name: `Divider ${index + 1} left endpoint`,
      exact: true,
    });
    expect(
      Math.abs(Number(await slider.getAttribute("aria-valuenow")) - expected),
    ).toBeLessThanOrEqual(3);
  }
  await page
    .getByText("Adjust zone and divider positions", { exact: true })
    .click();
  await page.getByLabel("Zone left (%)", { exact: true }).fill("10");
  await page.getByLabel("Zone right (%)", { exact: true }).fill("90");
  await page
    .getByRole("button", { name: "Detect shelf dividers again", exact: true })
    .click();
  await expect(
    page.getByText(
      "Suggested dividers: check every shelf, then confirm to analyze.",
      { exact: true },
    ),
  ).toBeVisible({ timeout: 20000 });
  await expect(page.getByRole("slider")).toHaveCount(6);
});

test("thick shelf rails do not split into separate shelves", async ({
  page,
}) => {
  await setup(page);
  await page
    .locator('input[type="file"]')
    .setInputFiles(await shelfImage(page, true, false, 36));
  await expect(
    page.getByText("3 shelves in the selected zone", { exact: true }),
  ).toBeVisible({ timeout: 20000 });
  await expect(page.getByRole("slider")).toHaveCount(4);
});
