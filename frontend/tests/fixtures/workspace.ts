import { expect, type Page } from "@playwright/test";

export const products = [
  {
    productId: "product-1",
    skuCode: "COFFEE-250",
    productName: "Signature coffee",
    categoryName: "Beverages",
    isActive: true,
    referenceImages: [],
    thumbnailUrl: null,
    referenceImageUrl: null,
  },
  {
    productId: "product-2",
    skuCode: "TEA-100",
    productName: "Green tea",
    categoryName: "Beverages",
    isActive: false,
    referenceImages: [],
    thumbnailUrl: null,
    referenceImageUrl: null,
  },
];
const planogram = {
  planogramId: "plan-1",
  code: "SHELF-01",
  name: "Beverage display",
  storeId: "store-1",
  status: "DRAFT",
  layout: { rows: 2, columns: 3 },
  products: [],
  competitorProducts: [],
  kpiRules: {},
  targetMetrics: {},
};
export const stores = [
  {
    storeId: "store-1",
    storeCode: "CENTRAL",
    storeName: "Central store",
    region: "City center",
    address: "12 Main Street",
    isActive: true,
    gpsLat: null,
    gpsLong: null,
  },
];

export async function mockWorkspace(
  page: Page,
  role = "ADMIN",
  catalog = products,
) {
  await page.addInitScript(() =>
    localStorage.setItem("token", "ui-test-token"),
  );
  await page.route("http://127.0.0.1:5173/api/**", async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname.replace("/api", "");
    if (path.endsWith("/page")) {
      const source =
        path === "/products/page"
          ? catalog
          : path === "/planograms/page"
            ? [planogram]
            : path === "/stores/page"
              ? stores
              : path === "/system/organization-registrations/page"
                ? [
                    {
                      registrationId: "reg-1",
                      orgName: "Demo Retail",
                      status: "PENDING",
                      contactName: "Alex",
                      contactEmail: "alex@example.test",
                      requestedPlan: "TRIAL",
                    },
                  ]
                : [];
      const search = (url.searchParams.get("search") || "").toLowerCase();
      const status = url.searchParams.get("status") || "";
      const filtered = source.filter(
        (item) =>
          (!search || JSON.stringify(item).toLowerCase().includes(search)) &&
          (!status ||
            !("isActive" in item) ||
            item.isActive === (status === "ACTIVE")),
      );
      const page = Number(url.searchParams.get("page") || 0);
      const size = Number(url.searchParams.get("size") || 20);
      const totalPages = Math.ceil(filtered.length / size);
      return route.fulfill({
        json: {
          content: filtered.slice(page * size, (page + 1) * size),
          page,
          size,
          totalElements: filtered.length,
          totalPages,
          first: page === 0,
          last: page + 1 >= totalPages,
        },
      });
    }
    let body: unknown;
    if (path === "/auth/me")
      body = {
        userId: "user-1",
        username: "reviewer",
        fullName: "Alex Morgan",
        email: "alex@example.test",
        role,
        orgId: role === "SYSTEM_ADMIN" ? null : "org-1",
        isActive: true,
      };
    else if (path === "/products") body = products;
    else if (path === "/products/product-1")
      body = {
        ...products[0],
        brandId: null,
        categoryId: null,
        barcode: null,
        description: null,
      };
    else if (
      path.endsWith("/images") ||
      path === "/brands" ||
      path === "/categories" ||
      path.endsWith("/embeddings")
    )
      body = [];
    else if (path === "/stores") body = stores;
    else if (path === "/planograms") body = [planogram];
    else if (path === "/dashboard/overview")
      body = {
        totalInspections: 24,
        completedInspections: 20,
        pendingInspections: 2,
        processingInspections: 1,
        failedInspections: 1,
        averagePlanogramComplianceScore: 92.5,
        eligiblePlanogramComplianceSessions: 20,
        inspectionTrend: [
          { date: "2026-11-01", inspectionCount: 8 },
          { date: "2026-11-02", inspectionCount: 16 },
        ],
        complianceTrend: [],
        recentInspections: [],
        recentStores: [],
      };
    else if (path === "/system/organizations") body = [];
    else if (path === "/system/organization-registrations")
      body = [
        {
          registrationId: "reg-1",
          orgName: "Demo Retail",
          status: "PENDING",
          contactName: "Alex",
          contactEmail: "alex@example.test",
          requestedPlan: "TRIAL",
        },
      ];
    else if (path === "/users") body = [];
    else if (path === "/inspections")
      body = {
        content: [],
        totalElements: 0,
        totalPages: 0,
        page: 0,
        size: Number(url.searchParams.get("size") || 20),
        first: true,
        last: true,
      };
    else if (
      path === "/planograms/plan-1" ||
      path === "/planograms/plan-1/status"
    )
      body = { ...planogram, ...route.request().postDataJSON() };
    else if (path.startsWith("/inspections/session-"))
      body = {
        sessionId: path.split("/").at(-1),
        status: path.endsWith("pending") ? "PENDING" : "COMPLETED",
        createdAt: "2026-11-01T10:00:00Z",
        completedAt: null,
        detectedObjects: [],
        sessionKpiResults: [],
        complianceResult: null,
        totalComplianceScore: null,
        recognitionScore: null,
        failureReason: null,
        mediaAsset: {
          originalImageUrl: "/images/base-terrain.jpg",
          resultImageUrl: null,
          fileSize: null,
          imageWidth: 1375,
          imageHeight: 768,
          qualityWarnings: [],
        },
        context: null,
        inspectionSnapshot: {
          snapshotVersion: "snapshot-v1",
          storeId: "store-1",
          storeName: "Central store",
          planogramId: "plan-1",
          planogramName: "Beverage display",
          products: [],
          competitorProductIds: [],
          kpiRules: {},
          targetMetrics: {},
          layout: { rows: 2, columns: 3 },
        },
      };
    else if (path === "/auth/logout") body = {};
    else
      return route.fulfill({
        status: 404,
        json: { message: `Unmocked endpoint ${path}` },
      });
    await route.fulfill({ json: body });
  });
}

export async function expectNoOverflow(page: Page) {
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBeTruthy();
}
