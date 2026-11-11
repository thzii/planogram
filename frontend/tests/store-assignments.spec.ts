import { expect, test, type Page } from "@playwright/test";
import { expectNoOverflow, mockWorkspace, stores } from "./fixtures/workspace";

const users = [
  {
    userId: "agent-a",
    username: "morgan",
    fullName: "Morgan Agent",
    email: "morgan@example.test",
    role: "FIELD_AGENT",
    isActive: true,
  },
  {
    userId: "agent-b",
    username: "sam",
    fullName: "Sam Manager",
    email: "sam@example.test",
    role: "SALES_MANAGER",
    isActive: true,
  },
];
const catalog = [
  stores[0],
  {
    ...stores[0],
    storeId: "store-2",
    storeCode: "NORTH",
    storeName: "North store",
    address: "48 North Avenue",
  },
  {
    ...stores[0],
    storeId: "store-3",
    storeCode: "CLOSED",
    storeName: "Closed store",
    isActive: false,
  },
];

async function assignmentsWorkspace(page: Page) {
  await mockWorkspace(page);
  const state = {
    assigned: new Map<string, Set<string>>([
      ["agent-a", new Set(["store-1"])],
      ["agent-b", new Set()],
    ]),
    failSave: false,
    failLoad: false,
    holdWrite: null as Promise<void> | null,
    holdRead: new Map<string, Promise<void>>(),
    writes: [] as { userId: string; storeId: string; method: string }[],
  };
  await page.route("**/api/users/page?**", (route) =>
    route.fulfill({
      json: {
        content: users,
        page: 0,
        size: 20,
        totalElements: 2,
        totalPages: 1,
        first: true,
        last: true,
      },
    }),
  );
  await page.route("**/api/stores", (route) =>
    route.fulfill({ json: catalog }),
  );
  await page.route("**/api/users/*/stores**", async (route) => {
    const parts = new URL(route.request().url()).pathname.split("/");
    const userId = parts[3];
    const storeId = parts[5];
    const method = route.request().method();
    const assigned = state.assigned.get(userId)!;
    if (method === "GET") {
      await state.holdRead.get(userId);
      return route.fulfill(
        state.failLoad
          ? {
              status: 503,
              json: { message: "Assignments are temporarily unavailable." },
            }
          : { json: catalog.filter((store) => assigned.has(store.storeId)) },
      );
    }
    state.writes.push({ userId, storeId, method });
    await state.holdWrite;
    if (state.failSave)
      return route.fulfill({
        status: 503,
        json: { message: "Store access could not be saved." },
      });
    if (method === "POST") assigned.add(storeId);
    else assigned.delete(storeId);
    return route.fulfill(
      method === "POST"
        ? { json: catalog.find((store) => store.storeId === storeId) }
        : { status: 204 },
    );
  });
  await page.goto("/admin/users");
  await page.getByRole("button", { name: /Morgan Agent/ }).click();
  return state;
}

test("store access supports search, filters, keyboard selection and automatic saving", async ({
  page,
}, testInfo) => {
  const state = await assignmentsWorkspace(page);
  const panel = page.getByRole("region", { name: "Store assignments" });
  await expect(
    panel.getByRole("checkbox", { name: "Central store", exact: true }),
  ).toBeChecked();
  await expect(panel.getByText("1 assigned", { exact: true })).toBeVisible();
  await expect(
    panel.getByRole("checkbox", { name: /Closed store/ }),
  ).toBeDisabled();
  await panel
    .getByRole("searchbox", { name: "Search store assignments" })
    .fill("48 North");
  const north = panel.getByRole("checkbox", {
    name: "North store",
    exact: true,
  });
  await expect(north).toBeVisible();
  await expect(panel.getByRole("checkbox")).toHaveCount(1);
  await north.focus();
  await north.press("Space");
  await expect(north).toBeChecked();
  await expect(panel.getByText("Store access granted.")).toBeVisible();
  await panel.getByRole("searchbox").fill("");
  await panel.getByRole("button", { name: "Assigned", exact: true }).click();
  await expect(panel.getByRole("checkbox")).toHaveCount(2);
  await north.click();
  await expect(panel.getByRole("checkbox")).toHaveCount(1);
  expect(state.writes).toEqual([
    { userId: "agent-a", storeId: "store-2", method: "POST" },
    { userId: "agent-a", storeId: "store-2", method: "DELETE" },
  ]);
  await expectNoOverflow(page);
  await page.screenshot({
    path: testInfo.outputPath("store-assignments.png"),
    fullPage: true,
  });
});

test("a failed save preserves the current selection and allows retry", async ({
  page,
}) => {
  const state = await assignmentsWorkspace(page);
  const panel = page.getByRole("region", { name: "Store assignments" });
  const north = panel.getByRole("checkbox", {
    name: "North store",
    exact: true,
  });
  await expect(north).toBeEnabled();
  state.failSave = true;
  await north.click();
  await expect(panel.getByRole("alert")).toContainText(
    "The system encountered an unexpected error.",
  );
  await expect(north).not.toBeChecked();
  await expect(north).toBeEnabled();
  state.failSave = false;
  await north.click();
  await expect(north).toBeChecked();
  await expect(panel.getByRole("alert")).toHaveCount(0);
});

test("switching users while saving keeps each user's assignments separate", async ({
  page,
}) => {
  const state = await assignmentsWorkspace(page);
  let releaseWrite!: () => void;
  state.holdWrite = new Promise<void>((resolve) => {
    releaseWrite = resolve;
  });
  const panel = page.getByRole("region", { name: "Store assignments" });
  const north = panel.getByRole("checkbox", {
    name: "North store",
    exact: true,
  });
  await expect(north).toBeEnabled();
  await north.click();
  await expect(panel.getByText("Saving store access…")).toBeVisible();
  await expect(north).toBeDisabled();
  await page.getByRole("button", { name: /Sam Manager/ }).click();
  await expect(
    panel.getByRole("checkbox", { name: "Central store", exact: true }),
  ).not.toBeChecked();
  releaseWrite();
  await expect
    .poll(() => state.assigned.get("agent-a")?.has("store-2"))
    .toBe(true);
  await expect(north).not.toBeChecked();
  await expect(panel.getByText("0 assigned", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: /Morgan Agent/ }).click();
  await expect(north).toBeChecked();
});

test("loading another user hides previous selections and load failures can be retried", async ({
  page,
}) => {
  const state = await assignmentsWorkspace(page);
  const panel = page.getByRole("region", { name: "Store assignments" });
  await expect(panel.getByRole("checkbox")).toHaveCount(3);
  let releaseRead!: () => void;
  state.holdRead.set(
    "agent-b",
    new Promise<void>((resolve) => {
      releaseRead = resolve;
    }),
  );
  state.failLoad = true;
  await page.getByRole("button", { name: /Sam Manager/ }).click();
  await expect(panel.getByText("Loading store assignments…")).toBeVisible();
  await expect(panel.getByRole("checkbox")).toHaveCount(0);
  releaseRead();
  await expect(panel.getByRole("alert")).toContainText(
    "The system encountered an unexpected error.",
  );
  state.failLoad = false;
  await panel.getByRole("button", { name: "Try again", exact: true }).click();
  await expect(panel.getByRole("checkbox")).toHaveCount(3);
  await expect(
    panel.getByRole("checkbox", { name: "Central store", exact: true }),
  ).not.toBeChecked();
});

test("status switches support keyboard use and Vietnamese store assignments fit narrow screens", async ({
  page,
}) => {
  await assignmentsWorkspace(page);
  await page.goto("/stores");
  await page.getByRole("button", { name: "Add store", exact: true }).click();
  const active = page.getByRole("switch", {
    name: "Active store",
    exact: true,
  });
  await expect(active).toBeChecked();
  await active.focus();
  await active.press("Space");
  await expect(active).not.toBeChecked();
  await page.goto("/admin/users");
  await page.getByRole("button", { name: /Morgan Agent/ }).click();
  await page
    .getByRole("combobox", { name: "Language", exact: true })
    .selectOption("vi");
  await page.setViewportSize({ width: 320, height: 900 });
  const panel = page.getByRole("region", { name: "Phân quyền cửa hàng" });
  await expect(
    panel.getByRole("searchbox", { name: "Tìm cửa hàng để phân quyền" }),
  ).toBeVisible();
  await expectNoOverflow(page);
});
