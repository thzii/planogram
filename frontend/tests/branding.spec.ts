import { expect, test } from "@playwright/test";
import { expectNoOverflow, mockWorkspace } from "./fixtures/workspace";

test("generated logo loads in public and workspace branding", async ({
  page,
}) => {
  await mockWorkspace(page);
  const asset = await page.request.get("/brand/logo.png");
  expect(asset.status()).toBe(200);
  expect(asset.headers()["content-type"]).toContain("image/png");

  for (const route of ["/", "/products"]) {
    await page.goto(route);
    const marks = page.locator(".brand-wordmark > img.brand-mark");
    await expect(marks.first()).toHaveAttribute("src", "/brand/logo.png");
    await expect
      .poll(() =>
        marks.evaluateAll(
          (images) =>
            images.length > 0 &&
            images.every(
              (image) =>
                image instanceof HTMLImageElement &&
                image.complete &&
                image.naturalWidth > 0,
            ),
        ),
      )
      .toBe(true);
    await expect(page.locator('link[rel="icon"]')).toHaveAttribute(
      "href",
      "/brand/logo.png",
    );
    await expectNoOverflow(page);
  }
});
