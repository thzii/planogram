import { ArrowRight } from "lucide-react";
import { useState, type FormEvent } from "react";
import axiosClient from "../api/axiosClient";
import { apiErrorMessage } from "../api/errors";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import Field from "../components/ui/Field";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import AuthLayout from "../layouts/AuthLayout";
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
    <AuthLayout title={sent ? t("Check your inbox.") : t("Forgot password")}>
      {sent ? (
        <div className="auth-success">
          <Alert tone="success">
            {t("If the account exists, check your email for a reset link.")}
          </Alert>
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
