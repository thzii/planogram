import BackLink from "../components/ui/BackLink";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import PublicLayout from "../layouts/PublicLayout";
const areas = [
  {
    code: "01",
    title: "Generalized Category Discovery",
    status: "Experimental",
    description: "Group known and new products.",
  },
  {
    code: "02",
    title: "Out-of-Distribution Detection",
    status: "Future direction",
    description: "Detect products outside the catalog.",
  },
  {
    code: "03",
    title: "Novel Category Discovery",
    status: "Future direction",
    description: "Discover new product categories.",
  },
];
export default function Research() {
  useI18n();
  return (
    <PublicLayout className="research-page">
      <main>
        <header className="research-intro">
          <div>
            <h1>{t("Research")}</h1>
          </div>
        </header>
        <section aria-label={t("Research directions")}>
          {areas.map((area) => (
            <article className="research-row" key={area.code}>
              <span className="research-code">{area.code}</span>
              <div>
                <h2>{t(area.title)}</h2>
                <p>{t(area.description)}</p>
              </div>
              <span
                className={`research-status ${area.status === "Experimental" ? "is-experimental" : ""}`}
              >
                {t(area.status)}
              </span>
            </article>
          ))}
        </section>
        <aside className="research-note">
          <p className="mt-4">
            {t("Research concepts; not available features.")}
          </p>
          <BackLink to="/" label="Home" />
        </aside>
      </main>
    </PublicLayout>
  );
}
