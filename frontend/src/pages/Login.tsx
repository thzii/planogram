import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import AuthLayout from "../layouts/AuthLayout";
import Field from "../components/ui/Field";
import PasswordField from "../components/ui/PasswordField";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import axiosClient from "../api/axiosClient";
import { apiErrorMessage, logApiError } from "../api/errors";
import { homePathForRole, type LoginResponse } from "../api/auth";
import { useAuth } from "../auth/authContext";
export default function Login() {
  useI18n();
  const navigate = useNavigate();
  const { login } = useAuth();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    setError(null);
    setBusy(true);
    try {
      const { data } = await axiosClient.post<LoginResponse>("/auth/login", {
        username,
        password,
      });
      await login(data);
      navigate(homePathForRole(data.role), { replace: true });
    } catch (error) {
      setError(
        apiErrorMessage(
          error,
          t("Login failed. Please check your credentials."),
        ),
      );
      logApiError("Login request failed", error);
    } finally {
      setBusy(false);
    }
  };
  return (
    <AuthLayout
      eyebrow={t("Your daily perspective")}
      story={
        <>
          {t("Back to")}
          <br />
          {t("the ")}
          <em>{t("bigger picture.")}</em>
        </>
      }
      description={t(
        "Your products, your displays, your next insight. Everything is right where you left it.",
      )}
      title={t("Welcome back.")}
      subtitle={t("Sign in to your RetailVision workspace.")}
      footer={
        <>
          <span>{t("New around here?")}</span>
          <Link to="/signup">{t("Register your organization ↗")}</Link>
        </>
      }
    >
      <form onSubmit={submit} className="space-y-6">
        {error && <Alert>{error}</Alert>}
        <Field
          label={t("Username")}
          required
          autoComplete="username"
          value={username}
          onChange={setUsername}
          placeholder={t("Your username")}
        />
        <PasswordField
          label={t("Password")}
          required
          autoComplete="current-password"
          value={password}
          onChange={setPassword}
          placeholder={t("Your password")}
        />
        <div className="text-right">
          <Link
            to="/forgot-password"
            className="text-[10px] font-medium text-lt-muted hover:text-brand"
          >
            {t("Forgot password?")}
          </Link>
        </div>
        <Button
          type="submit"
          variant="primary"
          loading={busy}
          className="w-full"
        >
          {busy ? t("Signing in…") : t("Enter workspace")}
          {!busy && <ArrowRight className="h-4 w-4" />}
        </Button>
      </form>
    </AuthLayout>
  );
}
