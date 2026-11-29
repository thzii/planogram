import { expect, test } from "@playwright/test";
import { mockWorkspace } from "./fixtures/workspace";

for (const complete of [true, false]) {
  test(`facing compliance ${complete ? "shows quantity-sensitive total" : "withholds a partial total"}`, async ({
    page,
  }) => {
    await mockWorkspace(page);
    await page.route("**/api/inspections/session-facing", (route) =>
      route.fulfill({
        json: {
          sessionId: "session-facing",
          status: "COMPLETED",
          createdAt: "2026-11-27T00:00:00Z",
          detectedObjects: [],
          sessionKpiResults: [],
          totalComplianceScore: complete ? 25 : null,
          recognitionScore: 100,
          mediaAsset: null,
          inspectionSnapshot: {
            snapshotVersion: "inspection-snapshot-v1",
            storeName: "Central store",
            planogramName: "Facing audit",
            products: [],
            layout: { rows: 1, columns: 1 },
          },
          complianceResult: {
            modelVersion: "planogram-compliance-v3",
            comparatorVersion: "3.0.0",
            scoreScope: "FACING_PLACEMENT",
            planogramComplianceStatus: complete ? "AVAILABLE" : "UNAVAILABLE",
            planogramComplianceScore: complete ? 25 : null,
            blockComplianceStatus: complete ? "AVAILABLE" : "PARTIAL",
            blockComplianceScore: 100,
            expectedFacings: 4,
            correctFacings: 1,
            presenceScore: complete ? 100 : null,
            evaluationCoverage: complete ? 100 : 50,
            quantityScore: 25,
            products: [],
            expectedBlocks: [],
            observedBlocks: [],
            matchedBlocks: [],
            limitations: [],
            evaluationLimitations: [],
          },
        },
      }),
    );
    await page.goto("/results/session-facing");
    await expect(
      page.getByText("Planogram compliance", { exact: true }),
    ).toBeVisible();
    await expect(page.locator("p.text-6xl")).toHaveText(
      complete ? "25.0%" : "Not scored",
    );
    await expect(
      page.getByText("Block placement: 100.0%", { exact: true }),
    ).not.toBeVisible();
    await page.getByText("Scoring details", { exact: true }).click();
    await expect(
      page.getByText("Block placement: 100.0%", { exact: true }),
    ).toBeVisible();
    await expect(
      page.getByText(`Evaluation coverage: ${complete ? "100.0" : "50.0"}%`, {
        exact: true,
      }),
    ).toBeVisible();
  });
}

test("shelf upload accepts 20 MiB and rejects files above the limit", async ({
  page,
}) => {
  await mockWorkspace(page);
  await page.goto("/analyze");
  const input = page.locator('input[type="file"]');
  await input.setInputFiles({
    name: "shelf-20mib.png",
    mimeType: "image/png",
    buffer: Buffer.alloc(20 * 1024 * 1024),
  });
  await expect(page.getByText(/shelf-20mib.png ·/)).toBeVisible();
  await expect(
    page.getByText("The image must be 20 MiB or smaller."),
  ).toHaveCount(0);
  await page.getByRole("button", { name: "Remove", exact: true }).click();
  await input.setInputFiles({
    name: "too-large.png",
    mimeType: "image/png",
    buffer: Buffer.alloc(20 * 1024 * 1024 + 1),
  });
  await expect(
    page.getByText("The image must be 20 MiB or smaller."),
  ).toBeVisible();
});

test("history shows the facing score instead of the placement subtotal", async ({
  page,
}) => {
  await mockWorkspace(page);
  await page.route("**/api/inspections?*", (route) =>
    route.fulfill({
      json: {
        content: [
          {
            sessionId: "session-facing",
            status: "COMPLETED",
            storeName: "Central store",
            planogramName: "Facing audit",
            createdAt: "2026-11-27T00:00:00Z",
            complianceModelVersion: "planogram-compliance-v3",
            planogramComplianceScore: 25,
            blockComplianceScore: 100,
          },
        ],
        page: 0,
        size: 20,
        totalElements: 1,
        totalPages: 1,
        first: true,
        last: true,
      },
    }),
  );
  await page.goto("/history");
  await expect(page.getByText("25%", { exact: true })).toBeVisible();
  await expect(
    page.getByText("Planogram compliance", { exact: true }),
  ).toBeVisible();
  await expect(page.getByText("100%", { exact: true })).toHaveCount(0);
});

for (const [name, verdict, score] of [
  ["pass", "Compliant", "100.0%"],
  ["surplus", "Non-compliant", "100.0%"],
  ["review", "Review required", "Not scored"],
]) {
  test(`v4 ${name} shows its verdict independently of score`, async ({
    page,
  }) => {
    await mockWorkspace(page);
    const { readFileSync } = await import("node:fs");
    const fixture = JSON.parse(
      readFileSync(
        new URL(
          `../../backend/planogram-backend/src/test/resources/audit-v4/${name}.json`,
          import.meta.url,
        ),
        "utf8",
      ),
    );
    await page.route("**/api/inspections/session-audit", (route) =>
      route.fulfill({
        json: {
          ...fixture,
          recognitionScore: name === "review" ? 0 : fixture.recognitionScore,
          sessionId: "session-audit",
          mediaAsset: null,
          inspectionSnapshot: {
            snapshotVersion: "inspection-snapshot-v1",
            storeName: "Central store",
            planogramName: "Audit",
            products: [],
            layout: { rows: 1, columns: 1 },
          },
        },
      }),
    );
    await page.goto("/results/session-audit");
    const summary = page.getByRole("region", { name: "Audit conclusion" });
    await expect(summary).toBeVisible();
    await expect(
      summary.getByText(verdict, { exact: true }).first(),
    ).toBeVisible();
    await expect(page.locator("p.text-6xl")).toHaveText(score);
    const scores = page.getByRole("region", { name: "Score summary" });
    await expect(scores).toBeVisible();
    const scoreBounds = await scores.boundingBox();
    const summaryBounds = await summary.boundingBox();
    expect(scoreBounds).not.toBeNull();
    expect(summaryBounds).not.toBeNull();
    expect(scoreBounds!.y).toBeLessThanOrEqual(summaryBounds!.y);
    const issues = summary.locator("details");
    if (await issues.count()) await expect(issues).not.toHaveAttribute("open");
    if (name === "surplus") {
      await summary.locator("summary").click();
      await expect(
        summary.getByText("Expected / observed: 4 / 6", { exact: true }),
      ).toBeVisible();
      await expect(
        summary.getByRole("button", { name: "Show evidence on image" }),
      ).toBeVisible();
    }
    if (name === "review") {
      await summary.locator("summary").click();
      await expect(
        scores.getByText("Recognized objects:", { exact: false }),
      ).toContainText("0.0%");
      await expect(
        summary.getByText("Not confirmed", { exact: true }),
      ).toBeVisible();
    }
  });
}

test("capture confirmation is sent explicitly and resets when the image changes", async ({
  page,
}) => {
  await mockWorkspace(page);
  const planogram = {
    planogramId: "plan-1",
    name: "Audit",
    code: "PLAN",
    storeId: "store-1",
    status: "ACTIVE",
    validFrom: "2026-01-01",
    validTo: "2099-01-01",
    layout: { rows: 1, columns: 1 },
    products: [],
  };
  await page.route("**/api/planograms?*", (route) =>
    route.fulfill({ json: [planogram] }),
  );
  await page.route("**/api/media/upload", (route) =>
    route.fulfill({
      json: { fileUrl: "/api/media/files/org-1/inspections/image.png" },
    }),
  );
  let submitted: Record<string, unknown> | undefined;
  await page.route("**/api/inspections/analyze", (route) => {
    submitted = route.request().postDataJSON();
    return route.fulfill({
      status: 409,
      json: { message: "Test keeps the form visible" },
    });
  });
  await page.goto("/analyze");
  await page
    .getByRole("combobox", { name: "Store", exact: true })
    .selectOption("store-1");
  await page
    .getByRole("combobox", { name: "Planogram", exact: true })
    .selectOption("plan-1");
  const input = page.locator('input[type="file"]');
  const image = {
    name: "shelf.png",
    mimeType: "image/png",
    buffer: Buffer.from(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a0p0AAAAASUVORK5CYII=",
      "base64",
    ),
  };
  await input.setInputFiles(image);
  const confirm = page.getByLabel(
    "Full shelf shown; all products are clear and unobstructed.",
  );
  await expect(confirm).not.toBeChecked();
  await confirm.check();
  await page
    .getByRole("button", { name: "Confirm and analyze", exact: true })
    .click();
  await expect.poll(() => submitted?.fullShelfConfirmed).toBe(true);
  expect(submitted).not.toHaveProperty("emptyShelfConfirmed");
  await expect(
    page.getByLabel(
      "The complete shelf is visibly empty (only confirm if there are no products).",
      { exact: true },
    ),
  ).toHaveCount(0);
  await input.setInputFiles({ ...image, name: "another-shelf.png" });
  await expect(confirm).not.toBeChecked();
});

test("historical empty-shelf conflicts explain why a recognized shelf is not scored", async ({
  page,
}) => {
  await mockWorkspace(page);
  const { readFileSync } = await import("node:fs");
  const fixture = JSON.parse(
    readFileSync(
      new URL(
        "../../backend/planogram-backend/src/test/resources/audit-v4/review.json",
        import.meta.url,
      ),
      "utf8",
    ),
  );
  await page.route("**/api/inspections/session-empty-conflict", (route) =>
    route.fulfill({
      json: {
        ...fixture,
        sessionId: "session-empty-conflict",
        mediaAsset: null,
        recognitionScore: 100,
        detectedObjects: [
          {
            objectID: "detected-1",
            productID: "product-1",
            objectType: "object",
            bboxX: 10,
            bboxY: 10,
            bboxW: 10,
            bboxH: 10,
          },
        ],
        complianceResult: {
          ...fixture.complianceResult,
          captureCoverage: "UNVERIFIED",
          captureEvidence: {
            fullShelfConfirmed: true,
            emptyShelfConfirmed: true,
            source: "INSPECTOR_CONFIRMATION",
            confirmedBy: "inspector-1",
            confirmedAt: "2026-11-29T00:00:00Z",
          },
        },
        inspectionSnapshot: {
          snapshotVersion: "inspection-snapshot-v1",
          storeName: "Central store",
          planogramName: "Audit",
          products: [],
          layout: { rows: 1, columns: 1 },
        },
      },
    }),
  );
  await page.goto("/results/session-empty-conflict");
  const scores = page.getByRole("region", { name: "Score summary" });
  await expect(scores.getByText("Not scored", { exact: true })).toBeVisible();
  await expect(
    scores.getByText(
      "The shelf was marked empty, but products were detected. Start a new analysis for this image.",
      { exact: true },
    ),
  ).toBeVisible();
  await expect(
    scores.getByText("Full-shelf confirmation required.", { exact: true }),
  ).toHaveCount(0);
});
