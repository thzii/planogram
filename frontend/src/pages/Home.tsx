import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useAuth } from "../auth/authContext";
import { homePathForRole } from "../api/auth";
import { ArrowDown, ArrowUpRight, ArrowRight } from "lucide-react";
import { Link } from "react-router-dom";
import PublicLayout from "../layouts/PublicLayout";
import ShelfExplorer from "../features/home/ShelfExplorer";
export default function Home() {
  useI18n();
  const { user } = useAuth();
  const workspacePath = user ? homePathForRole(user.role) : "/login";
  return (
    <PublicLayout className="home-page">
      <main>
        <section className="home-hero">
          <ShelfExplorer>
            <div className="hero-copy">
              <p className="hero-kicker">
                {t("A fresh perspective on retail")}
              </p>
              <h1>
                {t("Every shelf.")}
                <br />
                <em>{t("A bigger picture.")}</em>
              </h1>
              <p className="hero-description">
                {t("Recognize products. Check shelf layouts.")}
              </p>
            </div>
            <div className="hero-scene-action">
              <span>{t("See what’s on your shelves.")}</span>
              <Link to="/analyze" className="editorial-cta">
                {t("Analyze a shelf")}
                <ArrowUpRight />
              </Link>
            </div>
          </ShelfExplorer>
          <div className="hero-bottom">
            <span>{t("Computer vision. A human perspective.")}</span>
            <a href="#workflow">
              {t("Discover the workflow")}
              <ArrowDown />
            </a>
            <span className="hero-edition">{t("THE RETAIL SERIES — 01")}</span>
          </div>
        </section>
        <section id="workflow" className="workflow-section">
          <div className="workflow-intro">
            <span className="eyebrow">{t("02 / From capture to clarity")}</span>
            <h2>
              {t("A simple flow.")}
              <br />
              <em>{t("A sharper view.")}</em>
            </h2>
            <p>{t("Products, planograms and inspections.")}</p>
            <Link to="/signup" className="text-link">
              {t("Create your workspace")}
              <ArrowUpRight />
            </Link>
          </div>
          <div className="workflow-steps">
            {[
              [
                "01",
                t("Build your reference."),
                t("Add products and reference images."),
                t("Product library"),
                "/products",
              ],
              [
                "02",
                t("Put the plan in place."),
                t("Arrange products on shelves."),
                t("Planogram studio"),
                "/planograms",
              ],
              [
                "03",
                t("See how it measures up."),
                t("Upload a shelf photo and review results."),
                t("Inspection workspace"),
                "/analyze",
              ],
            ].map(([number, title, description, label, path]) => (
              <article key={number}>
                <span className="workflow-number">{number}</span>
                <div>
                  <span className="eyebrow">{t(label)}</span>
                  <h3>{t(title)}</h3>
                  <p>{t(description)}</p>
                </div>
                <Link
                  className="workflow-arrow-link"
                  to={path}
                  aria-label={`Open ${label.toLowerCase()}`}
                >
                  <ArrowUpRight className="workflow-arrow" />
                </Link>
              </article>
            ))}
          </div>
        </section>
        <section className="home-closing">
          <span className="eyebrow">
            {t("Less guesswork. More perspective.")}
          </span>
          <h2>
            {t("Your next insight")}
            <br />
            {t("is ")}
            <em>{t("on the shelf.")}</em>
          </h2>
          <Link
            to={workspacePath}
            className="editorial-cta editorial-cta--light"
          >
            {t("Step into your workspace")}
            <span>
              <ArrowRight />
            </span>
          </Link>
          <div className="closing-shelf" aria-hidden="true">
            {Array.from({ length: 9 }, (_, index) => (
              <i key={index} />
            ))}
          </div>
        </section>
      </main>
    </PublicLayout>
  );
}
