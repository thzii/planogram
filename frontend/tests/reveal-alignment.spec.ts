import { expect, test } from "@playwright/test";

test("shelf images remain registered while hovering, toggling and resizing", async ({
  page,
}, testInfo) => {
  await page.goto("/");
  const stage = page.getByTestId("shelf-explorer");
  const base = stage.locator(":scope > img");
  const reveal = page.getByTestId("shelf-reveal");
  const overlay = reveal.locator("img");
  await Promise.all([
    base.evaluate((e) => (e as HTMLImageElement).decode()),
    overlay.evaluate((e) => (e as HTMLImageElement).decode()),
  ]);
  const aligned = async () => {
    const [a, b] = await Promise.all([
      base.boundingBox(),
      overlay.boundingBox(),
    ]);
    expect(a).not.toBeNull();
    expect(b).not.toBeNull();
    for (const key of ["x", "y", "width", "height"] as const)
      expect(Math.abs(a![key] - b![key])).toBeLessThan(0.5);
    const sizes = await stage.locator("img").evaluateAll((images) =>
      images.map((image) => ({
        w: (image as HTMLImageElement).naturalWidth,
        h: (image as HTMLImageElement).naturalHeight,
      })),
    );
    expect(sizes[0]).toEqual(sizes[1]);
  };
  await stage.evaluate((element) => {
    element.addEventListener("pointermove", (event) => {
      const pointer = event as PointerEvent;
      element.dataset.pointerX = String(pointer.clientX);
      element.dataset.pointerY = String(pointer.clientY);
    });
  });
  for (const scale of [1, 0.85, 1.2]) {
    await stage.evaluate((element, factor) => {
      element.style.transformOrigin = "top left";
      element.style.transform = `scale(${factor})`;
    }, scale);
    // Touch devices use the explicit full-analysis toggle, not pointer hover.
    if (testInfo.project.use.isMobile) {
      await aligned();
      continue;
    }
    const size = await stage.boundingBox();
    for (const [x, y] of [
      [0.2, 0.2],
      [0.5, 0.5],
      [0.8, 0.7],
    ]) {
      await stage.hover({
        position: { x: size!.width * x, y: size!.height * y },
      });
      await expect(reveal).toHaveAttribute("data-active", "true");
      const expected = await stage.evaluate((element) => {
        const rect = element.getBoundingClientRect();
        return {
          x:
            ((Number(element.dataset.pointerX) - rect.left) *
              element.clientWidth) /
            rect.width,
          y:
            ((Number(element.dataset.pointerY) - rect.top) *
              element.clientHeight) /
            rect.height,
        };
      });
      await expect
        .poll(() =>
          reveal.evaluate(
            (element, point) =>
              Math.max(
                Math.abs(
                  parseFloat(element.style.getPropertyValue("--reveal-x")) -
                    point.x,
                ),
                Math.abs(
                  parseFloat(element.style.getPropertyValue("--reveal-y")) -
                    point.y,
                ),
              ),
            expected,
          ),
        )
        .toBeLessThan(1);
      await aligned();
    }
  }
  await stage.evaluate((element) => {
    element.style.transform = "";
  });
  await page.screenshot({ path: testInfo.outputPath("hover.png") });
  await page.getByRole("button", { name: "Show full analysis" }).click();
  await aligned();
  await page.screenshot({ path: testInfo.outputPath("full.png") });
  await page.setViewportSize({ width: 1024, height: 768 });
  await aligned();
  await page.getByRole("button", { name: "Hide analysis" }).click();
  await expect(reveal).not.toHaveClass(/shelf-reveal--all/);
});
