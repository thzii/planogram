import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import AuthLayout from "../layouts/AuthLayout";
import Field from "../components/ui/Field";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import { apiErrorMessage } from "../api/errors";
import {
  submitOrganizationRegistration,
  type RegistrationRequest,
} from "../api/organizations";
const initial: RegistrationRequest = {
  orgName: "",
  contactName: "",
  contactEmail: "",
  contactPhone: "",
  requestedPlan: "TRIAL",
};
export default function Signup() {
  useI18n();
  const [form, setForm] = useState(initial);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      await submitOrganizationRegistration(form);
      setDone(true);
    } catch (error) {
      setError(
        apiErrorMessage(error, t("Could not submit your registration.")),
      );
    } finally {
      setBusy(false);
    }
  };
  return (
    <AuthLayout
      eyebrow={t("A place for your team")}
      story={
        <>
          {t("Good displays")}
          <br />
          <em>{t("start here.")}</em>
        </>
      }
      description={t(
        "Bring your catalog, shelf plans and store inspections into one shared perspective.",
      )}
      onboarding
      title={done ? t("You’re on the list.") : t("Start your workspace.")}
      subtitle={
        done
          ? t("Your organization request has been received.")
          : t(
              "Tell us about your organization. After approval, your first administrator will receive a secure setup email.",
            )
      }
      footer={
        <>
          <span>{t("Already have a workspace?")}</span>
          <Link to="/login">{t("Sign in ↗")}</Link>
        </>
      }
    >
      {done ? (
        <div className="auth-success">
          <Alert tone="success">
            {t(
              "Request received. We’ll review your details and send the activation link to your contact email.",
            )}
          </Alert>
          <p>{t("Please check your inbox for the next step.")}</p>
        </div>
      ) : (
        <form
          onSubmit={submit}
          className="grid grid-cols-1 gap-5 sm:grid-cols-2"
        >
          <Field
            label={t("Organization name")}
            required
            className="sm:col-span-2"
            value={form.orgName}
            onChange={(orgName) => setForm({ ...form, orgName })}
          />
          <Field
            label={t("Contact name")}
            required
            value={form.contactName}
            onChange={(contactName) => setForm({ ...form, contactName })}
          />
          <Field
            label={t("Phone")}
            type="tel"
            value={form.contactPhone}
            onChange={(contactPhone) => setForm({ ...form, contactPhone })}
          />
          <Field
            label={t("Work email")}
            type="email"
            required
            className="sm:col-span-2"
            value={form.contactEmail}
            onChange={(contactEmail) => setForm({ ...form, contactEmail })}
          />
          <label className="text-xs font-medium text-lt-text sm:col-span-2">
            {t("Requested plan")}
            <select
              className="mt-2 w-full border border-lt-border bg-transparent px-3 py-3"
              value={form.requestedPlan}
              onChange={(event) =>
                setForm({
                  ...form,
                  requestedPlan: event.target
                    .value as RegistrationRequest["requestedPlan"],
                })
              }
            >
              <option value="TRIAL">
                {t("Trial — explore the workspace")}
              </option>
              <option value="PREMIUM">{t("Premium")}</option>
            </select>
          </label>
          {error && <Alert className="sm:col-span-2">{error}</Alert>}
          <Button
            type="submit"
            variant="primary"
            loading={busy}
            className="sm:col-span-2"
          >
            {busy ? t("Submitting…") : t("Submit for review")}
            <ArrowRight className="h-4 w-4" />
          </Button>
        </form>
      )}
    </AuthLayout>
  );
}
