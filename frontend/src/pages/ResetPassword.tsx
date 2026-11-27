import { ArrowRight } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link, useSearchParams } from "react-router-dom";
import axiosClient from "../api/axiosClient";
import { apiErrorMessage } from "../api/errors";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import PasswordField from "../components/ui/PasswordField";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import AuthLayout from "../layouts/AuthLayout";
export default function ResetPassword() {
  useI18n();
  const [params] = useSearchParams();
  const token = params.get("token") || "";
  const [form, setForm] = useState({ password: "", confirm: "" });
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(
    token ? null : t("This password reset link is invalid."),
  );
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy || !token) return;
    setError(null);
    if (form.password !== form.confirm)
      return setError(t("Password and confirmation do not match."));
    setBusy(true);
    try {
      await axiosClient.post("/auth/reset-password", {
        token,
        newPassword: form.password,
      });
      setDone(true);
    } catch (error) {
      setError(
        apiErrorMessage(
          error,
          t("This password reset link is invalid or expired."),
        ),
      );
    } finally {
      setBusy(false);
    }
  };
  return (
    <AuthLayout
      title={done ? t("You’re all set.") : t("Reset password")}
      footer={
        <>
          <span>{t("Need another reset link?")}</span>
          <Link to="/forgot-password">{t("Request a new link ↗")}</Link>
        </>
      }
    >
      {done ? (
        <div className="auth-success">
          <Alert tone="success">
            {t("Password updated. All devices signed out.")}
          </Alert>
          <Link to="/login" className="ui-link-button mt-6">
            {t("Sign in")}
            <ArrowRight className="h-4 w-4" />
          </Link>
        </div>
      ) : (
        <form onSubmit={submit} className="space-y-6">
          {error && <Alert>{error}</Alert>}
          <PasswordField
            label={t("New password")}
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
            value={form.password}
            onChange={(password) => setForm({ ...form, password })}
          />
          <PasswordField
            label={t("Confirm new password")}
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
            value={form.confirm}
            onChange={(confirm) => setForm({ ...form, confirm })}
          />
          <p className="text-[10px] leading-6 text-lt-muted">
            {t("At least 8 characters.")}
          </p>
          <Button
            type="submit"
            variant="primary"
            loading={busy}
            disabled={!token}
            className="w-full"
          >
            {busy ? t("Updating…") : t("Set new password")}
            <ArrowRight className="h-4 w-4" />
          </Button>
        </form>
      )}
    </AuthLayout>
  );
}
