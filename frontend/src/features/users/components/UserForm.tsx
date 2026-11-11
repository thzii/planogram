import type { FormEvent } from "react";
import type { CreateUserRequest } from "../../../api/users";
import Button from "../../../components/ui/Button";
import Field from "../../../components/ui/Field";
import PasswordField from "../../../components/ui/PasswordField";
import { useI18n } from "../../../i18n/useI18n";

export default function UserForm({
  form,
  onChange,
  onSubmit,
  busy,
}: {
  form: CreateUserRequest;
  onChange: (form: CreateUserRequest) => void;
  onSubmit: (event: FormEvent) => void;
  busy: boolean;
}) {
  const { t } = useI18n();
  return (
    <form
      className="lt-card mt-6 p-6"
      onSubmit={onSubmit}
      aria-label={t("Create user")}
    >
      <fieldset disabled={busy} className="grid min-w-0 gap-4 md:grid-cols-2">
        <Field
          required
          label={t("Username")}
          value={form.username}
          onChange={(username) => onChange({ ...form, username })}
          autoComplete="off"
        />
        <PasswordField
          required
          label={t("Temporary password")}
          value={form.password}
          onChange={(password) => onChange({ ...form, password })}
          autoComplete="new-password"
        />
        <Field
          required
          label={t("Full name")}
          value={form.fullName}
          onChange={(fullName) => onChange({ ...form, fullName })}
        />
        <Field
          required
          label={t("Email")}
          type="email"
          value={form.email}
          onChange={(email) => onChange({ ...form, email })}
        />
        <Field
          label={t("Phone")}
          type="tel"
          value={form.phone}
          onChange={(phone) => onChange({ ...form, phone })}
        />
        <label className="text-sm text-lt-muted">
          {t("Role")}
          <select
            className="mt-2 w-full border border-lt-border px-3 py-3"
            value={form.role}
            onChange={(event) =>
              onChange({
                ...form,
                role: event.target.value as CreateUserRequest["role"],
              })
            }
          >
            {(["ADMIN", "SALES_MANAGER", "FIELD_AGENT"] as const).map(
              (role) => (
                <option key={role} value={role}>
                  {t(role)}
                </option>
              ),
            )}
          </select>
        </label>
        <Button
          type="submit"
          variant="primary"
          loading={busy}
          className="md:col-span-2"
        >
          {t("Create user")}
        </Button>
      </fieldset>
    </form>
  );
}
