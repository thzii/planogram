import { expect, test } from "@playwright/test";
import {
  products,
  mockWorkspace,
  expectNoOverflow,
} from "./fixtures/workspace";

test("catalog search, filters and empty state work without horizontal overflow", async ({
  page,
}, testInfo) => {
  await mockWorkspace(page);
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto("/products");
  await expect(
    page.getByRole("heading", { name: "Product catalog" }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: "Signature coffee" }),
  ).toBeVisible();
  await expectNoOverflow(page);
  await page.screenshot({
    path: testInfo.outputPath("catalog.png"),
    fullPage: true,
    scale: "css",
  });
  await page
    .getByRole("searchbox", { name: "Search by product, SKU or category…" })
    .fill("nothing matches");
  await expect(
    page.getByRole("heading", { name: "No matching products" }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Clear filters" }).click();
  await page.getByRole("button", { name: "Inactive", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Green tea" })).toBeVisible();
  await expect(
    page.getByRole("heading", { name: "Signature coffee" }),
  ).toHaveCount(0);
  expect(errors).toEqual([]);
});

test("canceling a status change sends no mutation and restores keyboard focus", async ({
  page,
}, testInfo) => {
  await mockWorkspace(page);
  let mutations = 0;
  page.on("request", (request) => {
    if (request.method() !== "GET" && request.url().includes("/planograms/"))
      mutations++;
  });
  await page.goto("/planograms");
  const action = page.getByRole("button", { name: "Set ACTIVE", exact: true });
  await action.click();
  const dialog = page.getByRole("dialog", { name: "Update planogram status?" });
  await expect(dialog).toBeVisible();
  await page.keyboard.press("Shift+Tab");
  await expect(
    dialog.getByRole("button", { name: "Update status", exact: true }),
  ).toBeFocused();
  await page.keyboard.press("Tab");
  await expect(
    dialog.getByRole("button", { name: "Close dialog" }),
  ).toBeFocused();
  await page.screenshot({
    path: testInfo.outputPath("confirmation.png"),
    fullPage: true,
    scale: "css",
  });
  await page.keyboard.press("Escape");
  await expect(dialog).toHaveCount(0);
  await expect(action).toBeFocused();
  expect(mutations).toBe(0);
});

test("permanent deletion requires exact SKU and cancel preserves product", async ({
  page,
}) => {
  await mockWorkspace(page);
  let deletions = 0;
  page.on("request", (request) => {
    if (request.method() === "DELETE") deletions++;
  });
  await page.goto("/products/product-1/setup");
  await page.getByRole("button", { name: /delete product/i }).click();
  const dialog = page.getByRole("dialog", {
    name: "Permanently delete product?",
  });
  const submit = dialog.getByRole("button", {
    name: "Delete permanently",
    exact: true,
  });
  await expect(submit).toBeDisabled();
  await dialog.getByLabel("Type the SKU code to confirm").fill("WRONG");
  await expect(submit).toBeDisabled();
  await dialog.getByLabel("Type the SKU code to confirm").fill("COFFEE-250");
  await expect(submit).toBeEnabled();
  await dialog.getByRole("button", { name: "Cancel" }).click();
  expect(deletions).toBe(0);
  await expect(
    page.getByRole("heading", { name: "Manage Product" }),
  ).toBeVisible();
});

test("navigation adapts to role and mobile menu closes after navigation", async ({
  page,
}, testInfo) => {
  await mockWorkspace(page, "FIELD_AGENT");
  await page.goto("/products");
  await expect(
    page.getByRole("heading", { name: "Signature coffee" }),
  ).toBeVisible();
  if (testInfo.project.name === "mobile") {
    await page.getByRole("button", { name: "Open navigation" }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
  }
  if (testInfo.project.name === "desktop")
    await expect(
      page.getByRole("button", { name: "Open navigation" }),
    ).toBeHidden();
  const nav = page
    .getByRole("navigation", { name: "Workspace navigation" })
    .filter({ visible: true });
  await expect(nav.getByRole("link", { name: "Users & access" })).toHaveCount(
    0,
  );
  await expect(
    nav.getByRole("link", { name: "Stores", exact: true }),
  ).toHaveCount(0);
  await expect(
    page.getByRole("link", { name: "Add product", exact: true }),
  ).toHaveCount(0);
  await nav.getByRole("link", { name: "Planograms", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Planograms", exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expectNoOverflow(page);
});

test("duplicate form exposes errors within its modal", async ({ page }) => {
  await mockWorkspace(page);
  await page.route("**/api/planograms/plan-1/duplicate", (route) =>
    route.fulfill({ status: 409, json: { message: "Code already exists" } }),
  );
  await page.goto("/planograms");
  await page.getByRole("button", { name: "Duplicate", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Duplicate SHELF-01" });
  await dialog
    .getByRole("button", { name: "Duplicate planogram", exact: true })
    .click();
  await expect(dialog.getByRole("alert")).toBeVisible();
  await expect(dialog.getByLabel("New code")).toBeVisible();
});

test("login has labeled fields and fits the viewport", async ({
  page,
}, testInfo) => {
  await page.goto("/login");
  await expect(page.getByLabel("Username")).toBeVisible();
  await expect(page.getByLabel(/^Password/)).toBeVisible();
  await expectNoOverflow(page);
  await page.screenshot({
    path: testInfo.outputPath("login.png"),
    fullPage: true,
    scale: "css",
  });
});

test("confirming a status change sends one mutation and shows a dismissible toast", async ({
  page,
}) => {
  await mockWorkspace(page);
  let mutations = 0;
  page.on("request", (request) => {
    if (request.method() === "PATCH" && request.url().includes("/planograms/"))
      mutations++;
  });
  await page.goto("/planograms");
  await page.getByRole("button", { name: "Set ACTIVE", exact: true }).click();
  await page
    .getByRole("dialog")
    .getByRole("button", { name: "Update status", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(
    page.getByRole("status").filter({ hasText: "SHELF-01 is now ACTIVE." }),
  ).toBeVisible();
  expect(mutations).toBe(1);
  await page.getByRole("button", { name: "Dismiss notification" }).click();
  await expect(
    page.getByRole("status").filter({ hasText: "SHELF-01 is now ACTIVE." }),
  ).toHaveCount(0);
});

test("route navigation cancels a pending destructive dialog", async ({
  page,
}) => {
  await mockWorkspace(page);
  let deletions = 0;
  page.on("request", (request) => {
    if (request.method() === "DELETE") deletions++;
  });
  await page.goto("/products");
  await page.getByRole("link", { name: "Manage product" }).first().click();
  await page
    .getByRole("button", { name: /delete product permanently/i })
    .click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await page.goBack();
  await expect(
    page.getByRole("heading", { name: "Product catalog" }),
  ).toBeVisible();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  expect(deletions).toBe(0);
});

test("overview and store forms render with valid decimal coordinates", async ({
  page,
}, testInfo) => {
  await mockWorkspace(page);
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto("/overview");
  await expect(
    page.getByRole("heading", { name: "Store overview" }),
  ).toBeVisible();
  await expect(page.getByText("92.5%", { exact: true })).toBeVisible();
  await expectNoOverflow(page);
  await page.screenshot({
    path: testInfo.outputPath("overview.png"),
    fullPage: true,
    scale: "css",
  });
  await page.goto("/stores");
  await page.getByRole("button", { name: "Add store", exact: true }).click();
  await page.getByLabel("Store name").fill("North branch");
  await page.getByLabel("Latitude").fill("10.7769");
  await page.getByLabel("Longitude").fill("106.7009");
  expect(
    await page
      .getByLabel("Latitude")
      .evaluate((input: HTMLInputElement) => input.validity.valid),
  ).toBeTruthy();
  expect(
    await page
      .getByLabel("Longitude")
      .evaluate((input: HTMLInputElement) => input.validity.valid),
  ).toBeTruthy();
  await expectNoOverflow(page);
  expect(errors).toEqual([]);
});

test("registration rejection collects a reason in the app dialog", async ({
  page,
}) => {
  await mockWorkspace(page, "SYSTEM_ADMIN");
  let reason: string | undefined;
  await page.route(
    "**/api/system/organization-registrations/page?**",
    (route) =>
      route.fulfill({
        json: {
          content: [
            {
              registrationId: "reg-1",
              orgName: "Demo Retail",
              requestedPlan: "TRIAL",
              contactName: "Alex",
              contactEmail: "alex@example.test",
              status: reason ? "REJECTED" : "PENDING",
              rejectionReason: reason,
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
  await page.route(
    "**/api/system/organization-registrations/reg-1/reject",
    async (route) => {
      reason = route.request().postDataJSON().reason;
      await route.fulfill({
        json: {
          registrationId: "reg-1",
          orgName: "Demo Retail",
          status: "REJECTED",
          rejectionReason: reason,
        },
      });
    },
  );
  await page.goto("/system");
  await page.getByRole("button", { name: /Registration requests/ }).click();
  await page.getByRole("button", { name: "Reject", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Reject registration?" });
  await dialog
    .getByLabel("Reason for rejection")
    .fill("Please verify organization details.");
  await dialog.getByRole("button", { name: "Reject request" }).click();
  await expect(
    page.getByText("Please verify organization details.", { exact: true }),
  ).toBeVisible();
  expect(reason).toBe("Please verify organization details.");
});

for (const [route, heading] of [
  ["/analyze", "Analyze a shelf."],
  ["/planograms/create", "Create Planogram"],
  ["/planograms/plan-1", "Beverage display"],
  ["/planograms/plan-1/edit", "Edit Planogram"],
  ["/products/new", "Register a new SKU"],
  ["/products/product-1/setup", "Manage Product"],
  ["/history", "Every inspection, in one place"],
  ["/profile", "Profile & security"],
  ["/admin/users", "Users & access"],
  ["/results/session-review", "Beverage display"],
  ["/processing/session-pending", "Your shelf is next in line."],
] as const) {
  test(`full UI review: ${route}`, async ({ page }, testInfo) => {
    await mockWorkspace(page);
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.goto(route);
    await expect(
      page.getByRole("heading", { name: heading, exact: true }).first(),
    ).toBeVisible();
    await expectNoOverflow(page);
    await page.screenshot({
      path: testInfo.outputPath("page.png"),
      fullPage: true,
      scale: "css",
    });
    expect(errors).toEqual([]);
  });
}

test("home preserves the original diagonal shelf composition and pointer reveal", async ({
  page,
}, testInfo) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto("/");
  await expect(
    page.getByRole("heading", { name: /Every shelf/ }),
  ).toBeVisible();
  await page.waitForFunction(() => document.fonts.status === "loaded");
  await expect(page.getByLabel("Animated retail shelf")).toBeVisible();
  const video = page.getByLabel("Animated retail shelf");
  await video.scrollIntoViewIfNeeded();
  await expect
    .poll(() =>
      video.evaluate((element) => {
        const media = element as HTMLVideoElement;
        return !media.paused && media.currentTime > 1.8;
      }),
    )
    .toBe(true);
  expect(
    await video.evaluate((element) => (element as HTMLVideoElement).controls),
  ).toBe(false);
  expect(
    await video.evaluate((element) => (element as HTMLVideoElement).loop),
  ).toBe(true);
  await expect(
    page.getByRole("button", {
      name: /^(Play|Pause|Replay|Stop) shelf animation$/,
    }),
  ).toHaveCount(0);
  await page.waitForFunction(() => {
    const media = document.querySelector("video");
    return media && media.currentTime > 3;
  });
  await video.evaluate((element) => (element as HTMLVideoElement).pause());
  await page.screenshot({
    path: testInfo.outputPath("home.png"),
    fullPage: true,
    scale: "css",
  });
  const stage = page.getByTestId("shelf-explorer");
  await stage.scrollIntoViewIfNeeded();
  const videoBounds = await video.boundingBox();
  const stageBounds = await stage.boundingBox();
  expect(videoBounds).not.toBeNull();
  expect(stageBounds).not.toBeNull();
  if (videoBounds && stageBounds) {
    expect(videoBounds.x).toBeLessThan(stageBounds.x);
    expect(videoBounds.y).toBeLessThan(stageBounds.y);
    expect(videoBounds.x + videoBounds.width / 2).toBeLessThan(
      stageBounds.x + stageBounds.width / 2,
    );
    expect(videoBounds.y + videoBounds.height / 2).toBeLessThan(
      stageBounds.y + stageBounds.height / 2,
    );
  }
  if (testInfo.project.name === "desktop") {
    await stage.hover({ position: { x: 180, y: 170 } });
    await expect(page.getByTestId("shelf-reveal")).toHaveAttribute(
      "data-active",
      "true",
    );
    const point = await page
      .getByTestId("shelf-reveal")
      .evaluate((element) =>
        parseFloat(
          (element as HTMLElement).style.getPropertyValue("--reveal-x"),
        ),
      );
    expect(point).toBeCloseTo(180, 0);
  }
  const toggle = page.getByRole("button", { name: "Show full analysis" });
  await toggle.click();
  await expect(
    page.getByRole("button", { name: "Hide analysis" }),
  ).toHaveAttribute("aria-pressed", "true");
  await expectNoOverflow(page);
  expect(errors).toEqual([]);
});

for (const [route, heading] of [
  ["/research", /Beyond what/],
  ["/signup", "Start your workspace."],
  ["/forgot-password", "A little help signing in?"],
  ["/reset-password?token=review-token", "Make it a fresh start."],
  ["/not-a-real-page", "This one isn’t on the shelf."],
  ["/trial", "This one isn’t on the shelf."],
] as const) {
  test(`public UI review: ${route}`, async ({ page }, testInfo) => {
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.goto(route);
    await expect(page.getByRole("heading", { name: heading })).toBeVisible();
    await expectNoOverflow(page);
    await page.screenshot({
      path: testInfo.outputPath("page.png"),
      fullPage: true,
      scale: "css",
    });
    expect(errors).toEqual([]);
  });
}

test("reduced motion retains an accessible static shelf", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  await expect(
    page.getByRole("img", { name: "Retail shelf with products" }),
  ).toBeVisible();
  await expect(page.getByLabel("Animated retail shelf")).toHaveCount(0);
  await page.getByRole("button", { name: "Show full analysis" }).click();
  await expect(
    page.getByRole("button", { name: "Hide analysis" }),
  ).toHaveAttribute("aria-pressed", "true");
});

test("public forms preserve required fields and recovery behavior", async ({
  page,
}) => {
  await page.goto("/signup");
  await expect(page.getByLabel("Organization name")).toHaveAttribute(
    "required",
    "",
  );
  let registrations = 0;
  await page.route("**/api/organization-registrations", async (route) => {
    registrations++;
    await route.fulfill({ json: { registrationId: "review-1" } });
  });
  await page.getByLabel("Organization name").fill("Review Retail");
  await page.getByLabel("Contact name").fill("Alex");
  await page.getByLabel("Work email").fill("alex@example.test");
  await page.getByRole("button", { name: "Submit for review" }).click();
  await expect(
    page.getByRole("heading", { name: "You’re on the list." }),
  ).toBeVisible();
  expect(registrations).toBe(1);
  await page.goto("/forgot-password");
  await page.route("**/api/auth/forgot-password", (route) =>
    route.fulfill({ json: {} }),
  );
  await page.getByLabel("Email address").fill("alex@example.test");
  await page.getByRole("button", { name: "Send reset link" }).click();
  await expect(
    page.getByRole("heading", { name: "Check your inbox." }),
  ).toBeVisible();
});

test("new password confirmation stays visible and visibility controls work", async ({
  page,
}) => {
  await page.goto("/reset-password?token=review");
  await page
    .getByLabel(/^New password/)
    .first()
    .fill("first-password");
  await page.getByLabel(/^Confirm new password/).fill("different-password");
  await page.getByRole("button", { name: "Set new password" }).click();
  await expect(page.getByRole("alert")).toContainText("do not match");
  await page
    .getByRole("button", { name: "Show new password", exact: true })
    .click();
  await expect(page.locator("input").first()).toHaveAttribute("type", "text");
  await page
    .getByRole("button", { name: "Hide new password", exact: true })
    .click();
  await expect(page.locator("input").first()).toHaveAttribute(
    "type",
    "password",
  );
});

for (const [role, route, heading] of [
  ["SYSTEM_ADMIN", "/system", "Platform organizations"],
] as const) {
  test(`role workspace review: ${role}`, async ({ page }, testInfo) => {
    await mockWorkspace(page, role);
    await page.goto(route);
    await expect(page.getByRole("heading", { name: heading })).toBeVisible();
    await expectNoOverflow(page);
    await page.screenshot({
      path: testInfo.outputPath("page.png"),
      fullPage: true,
      scale: "css",
    });
  });
}

test("pagination requests server slices and resets after filtering", async ({
  page,
}) => {
  const catalog = Array.from({ length: 25 }, (_, index) => ({
    ...products[0],
    productId: index === 20 ? "product-1" : `item-${index}`,
    productName: `Product ${String(index + 1).padStart(2, "0")}`,
    skuCode: `SKU-${index}`,
  }));
  await mockWorkspace(page, "ADMIN", catalog);
  await page.goto("/products?size=10&sort=name");
  await expect(
    page.getByText("Showing 1–10 of 25", { exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Page 3", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Product 21", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByText("Showing 21–25 of 25", { exact: true }),
  ).toBeVisible();
  await expect(page).toHaveURL(/page=2/);
  await page.getByRole("searchbox").fill("Product 25");
  await expect(
    page.getByText("Showing 1–1 of 1", { exact: true }),
  ).toBeVisible();
  await expect(page).toHaveURL(/page=0/);
  await page.getByRole("searchbox").fill("");
  await expect(
    page.getByText("Showing 1–10 of 25", { exact: true }),
  ).toBeVisible();
  await page
    .getByRole("combobox", { name: "Items per page" })
    .selectOption("50");
  await expect(
    page.getByText("Showing 1–25 of 25", { exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("button", { name: "Next page" })).toHaveCount(0);
  await expectNoOverflow(page);
});

test("back from editing restores list page and filters, including nested planogram edit", async ({
  page,
}) => {
  const catalog = Array.from({ length: 21 }, (_, index) => ({
    ...products[0],
    productId: index === 20 ? "product-1" : `item-${index}`,
  }));
  await mockWorkspace(page, "ADMIN", catalog);
  await page.goto("/products?page=2&size=10&status=ACTIVE&sort=name");
  await page.getByRole("link", { name: /^Manage product:/ }).click();
  await page
    .getByRole("link", { name: "Back to products", exact: true })
    .click();
  await expect(page).toHaveURL(
    /products\?page=2&size=10&status=ACTIVE&sort=name$/,
  );
  await page.goto("/planograms?search=Beverage&sort=name");
  await page.getByRole("link", { name: "View layout" }).click();
  await page.getByRole("link", { name: "Edit Planogram", exact: true }).click();
  await page
    .getByRole("link", { name: "Back to planogram", exact: true })
    .click();
  await page
    .getByRole("link", { name: "Back to planograms", exact: true })
    .click();
  await expect(page).toHaveURL(/planograms\?search=Beverage&sort=name$/);
});

test("direct detail links have a safe back destination", async ({ page }) => {
  await mockWorkspace(page);
  await page.goto("/products/product-1/setup");
  await page
    .getByRole("link", { name: "Back to products", exact: true })
    .click();
  await expect(page).toHaveURL(/\/products$/);
  await expect(page.locator(".page-back-link")).toHaveCount(0);
});

test("language changes labels, API headers and errors, and persists after reload", async ({
  page,
}) => {
  await mockWorkspace(page);
  const languages: string[] = [];
  await page.route("**/api/products/page?**", async (route) => {
    const language = route.request().headers()["accept-language"];
    languages.push(language);
    await route.fulfill({
      status: 409,
      headers: { "content-language": language },
      json: {
        code: "DATA_CONFLICT",
        message:
          language === "vi"
            ? "Dữ liệu đã thay đổi, vui lòng thử lại."
            : "Data changed, please try again.",
      },
    });
  });
  await page.goto("/products");
  await page
    .getByRole("combobox", { name: "Language", exact: true })
    .selectOption("vi");
  await expect(page.locator("html")).toHaveAttribute("lang", "vi");
  await expect(
    page.getByRole("heading", { name: "Danh mục sản phẩm", exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("alert")).toContainText("Dữ liệu đã thay đổi");
  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("lang", "vi");
  await expect(page.getByRole("alert")).toContainText("Dữ liệu đã thay đổi");
  await expectNoOverflow(page);
  await page
    .getByRole("combobox", { name: "Ngôn ngữ", exact: true })
    .selectOption("en");
  await expect(page.getByRole("alert")).toContainText("Data changed");
  expect(languages).toContain("vi");
  expect(languages.at(-1)).toBe("en");
});

test("native form validation follows the selected language", async ({
  page,
}) => {
  await page.goto("/login");
  await page
    .getByRole("combobox", { name: "Language", exact: true })
    .selectOption("vi");
  const username = page.locator('input[autocomplete="username"]');
  await username.evaluate((input: HTMLInputElement) => input.reportValidity());
  await expect
    .poll(() =>
      username.evaluate((input: HTMLInputElement) => input.validationMessage),
    )
    .toBe("Vui lòng điền thông tin này.");
  await page
    .getByRole("combobox", { name: "Ngôn ngữ", exact: true })
    .selectOption("en");
  await username.evaluate((input: HTMLInputElement) => input.reportValidity());
  await expect
    .poll(() =>
      username.evaluate((input: HTMLInputElement) => input.validationMessage),
    )
    .toBe("Please complete this field.");
});

for (const route of ["/", "/login", "/signup"]) {
  test(`Vietnamese public layout fits a 320px viewport: ${route}`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 320, height: 900 });
    await page.addInitScript(() =>
      localStorage.setItem("retailvision.language", "vi"),
    );
    await page.goto(route);
    await expect(page.locator("html")).toHaveAttribute("lang", "vi");
    await expectNoOverflow(page);
  });
}

test("Vietnamese workspace pages share translated controls without overflow", async ({
  page,
}, testInfo) => {
  await mockWorkspace(page);
  await page.addInitScript(() =>
    localStorage.setItem("retailvision.language", "vi"),
  );
  for (const [route, title] of [
    ["/products", "Danh mục sản phẩm"],
    ["/planograms", "Sơ đồ trưng bày"],
    ["/stores", "Cửa hàng của bạn"],
    ["/admin/users", "Người dùng và quyền truy cập"],
    ["/history", "Mọi lần kiểm tra tại một nơi"],
  ]) {
    await page.goto(route);
    await expect(
      page.getByRole("heading", { name: title, exact: true }).first(),
    ).toBeVisible();
    await expect(
      page.getByRole("navigation", { name: "Phân trang", exact: true }),
    ).toBeVisible();
    await expectNoOverflow(page);
    await page.screenshot({
      path: testInfo.outputPath(`vi-${route.replaceAll("/", "-")}.png`),
      fullPage: true,
      scale: "css",
    });
  }
});
