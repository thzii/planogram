import { expect, test } from "@playwright/test";
import { mockWorkspace } from "./fixtures/workspace";

test("organization user form exposes only supported tenant roles", async ({
  page,
}) => {
  await mockWorkspace(page);
  await page.goto("/admin/users");
  await page.getByRole("button", { name: "Add user", exact: true }).click();
  const roles = page.getByRole("combobox", { name: "Role", exact: true });
  await expect(roles.locator("option")).toHaveCount(3);
  expect(
    await roles
      .locator("option")
      .evaluateAll((options) =>
        options.map((option) => option.getAttribute("value")),
      ),
  ).toEqual(["ADMIN", "SALES_MANAGER", "FIELD_AGENT"]);
});
