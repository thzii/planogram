import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useState, type FormEvent } from "react";
import { ArrowRight } from "lucide-react";
import AuthLayout from "../layouts/AuthLayout";
import Field from "../components/ui/Field";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import axiosClient from "../api/axiosClient";
import { apiErrorMessage } from "../api/errors";
export default function ForgotPassword() {
  useI18n();
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      await axiosClient.post("/auth/forgot-password", { email });
      setSent(true);
    } catch (error) {
      setError(
        apiErrorMessage(
          error,
          t("Password recovery is temporarily unavailable."),
        ),
      );
    } finally {
      setBusy(false);
    }
  };
  return (
    <AuthLayout
      eyebrow={t("Account recovery")}
      story={
        <>
          {t("Find your")}
          <br />
          <em>{t("way back.")}</em>
        </>
      }
      description={t(
        "A small reset, and you’re back to seeing the bigger picture.",
      )}
      title={sent ? t("Check your inbox.") : t("A little help signing in?")}
      subtitle={
        sent
          ? t("Your next step is in your email.")
          : t(
              "Enter your account email. We’ll send you a link to set a new password.",
            )
      }
    >
      {sent ? (
        <div className="auth-success">
          <Alert tone="success">
            {t(
              "If an active account matches this email, a reset link has been sent. Please check your inbox and spam folder.",
            )}
          </Alert>
          <p>{t("The link expires after 15 minutes.")}</p>
        </div>
      ) : (
        <form onSubmit={submit} className="space-y-6">
          {error && <Alert>{error}</Alert>}
          <Field
            label={t("Email address")}
            type="email"
            required
            autoComplete="email"
            value={email}
            onChange={setEmail}
            placeholder={t("you@company.com")}
          />
          <p className="text-[10px] leading-6 text-lt-muted">
            {t("The reset link works once and expires after 15 minutes.")}
          </p>
          <Button
            type="submit"
            variant="primary"
            loading={busy}
            className="w-full"
          >
            {busy ? t("Sending…") : t("Send reset link")}
            <ArrowRight className="h-4 w-4" />
          </Button>
        </form>
      )}
    </AuthLayout>
  );
}
