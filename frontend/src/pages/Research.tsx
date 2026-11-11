import BackLink from "../components/ui/BackLink";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import PublicLayout from "../layouts/PublicLayout";
const areas = [
  {
    code: "01",
    title: "Generalized Category Discovery",
    status: "Experimental",
    description:
      "Explore how known and unfamiliar products might be grouped from unlabeled shelf data, without assigning every category in advance.",
  },
  {
    code: "02",
    title: "Out-of-Distribution Detection",
    status: "Future direction",
    description:
      "Study how to recognize when a product falls outside the reference catalog, rather than forcing an uncertain match.",
  },
  {
    code: "03",
    title: "Novel Category Discovery",
    status: "Future direction",
    description:
      "Investigate how previously unseen product types might be discovered and organized in a changing retail environment.",
  },
];
export default function Research() {
  useI18n();
  return (
    <PublicLayout className="research-page">
      <main>
        <header className="research-intro">
          <span className="eyebrow">{t("Field notes / Research")}</span>
          <div>
            <h1>
              {t("Beyond what")}
              <br />
              {t("we ")}
              <em>{t("already know.")}</em>
            </h1>
            <p>
              {t(
                "A look at the questions behind better product recognition. These are research directions, separate from the inspection tools available today.",
              )}
            </p>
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
          <span className="eyebrow">{t("A note on availability")}</span>
          <p className="mt-4">
            {t(
              "The current workspace focuses on registered products and planogram compliance. The research described here is exploratory; it is not presented as a currently available product feature.",
            )}
          </p>
          <BackLink to="/" label="Back to the experience" />
        </aside>
      </main>
    </PublicLayout>
  );
}
