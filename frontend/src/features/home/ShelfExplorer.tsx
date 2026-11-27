import { ArrowUpRight, MousePointer2, ScanLine } from "lucide-react";
import { useState, type ReactNode } from "react";
import RevealLayer from "../../components/RevealLayer";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import { BG_IMAGE_1, BG_IMAGE_2 } from "./sceneAssets";
import ShelfMotion from "./ShelfMotion";

/** The original composition: motion above-left, isometric shelves below-right. */
export default function ShelfExplorer({ children }: { children?: ReactNode }) {
  useI18n();
  const [showAll, setShowAll] = useState(false);
  return (
    <section
      className="shelf-explorer"
      id="explore"
      aria-labelledby="explorer-title"
    >
      <h2 id="explorer-title" className="sr-only">
        {t("Explore every shelf perspective")}
      </h2>
      <div className="explorer-visual">
        <div className="explorer-stage" data-testid="shelf-explorer">
          <img
            src={BG_IMAGE_1}
            alt={t(
              "Isometric retail shelves used in the interactive illustration",
            )}
            draggable={false}
          />
          <RevealLayer image={BG_IMAGE_2} showAll={showAll} spotlightR={220} />
        </div>
        <div className="hero-motion">
          <ShelfMotion floating />
        </div>
        <div className="explorer-controls">
          <span className="explorer-hint explorer-hint--pointer">
            <MousePointer2 /> {t("Move across the shelf. See more.")}
          </span>
          <span className="explorer-hint explorer-hint--touch">
            <ScanLine /> {t("A closer look")}
          </span>
          <button
            type="button"
            aria-pressed={showAll}
            onClick={() => setShowAll((value) => !value)}
          >
            {showAll ? t("Hide analysis") : t("Show full analysis")}
            <ArrowUpRight />
          </button>
        </div>
      </div>
      {children}
    </section>
  );
}
