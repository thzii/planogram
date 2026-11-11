import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import Pagination from "../components/ui/Pagination";
import ListTools from "../components/ui/ListTools";
import Skeleton from "../components/ui/Skeleton";
import useListQuery from "../hooks/useListQuery";
import usePagedCollection from "../hooks/usePagedCollection";
import EmptyState from "../components/ui/EmptyState";
import PageHeader from "../components/ui/PageHeader";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import { useState } from "react";
import StoreAssignments from "../features/users/components/StoreAssignments";
import UserForm from "../features/users/components/UserForm";
import { apiErrorMessage } from "../api/errors";
import {
  createUser,
  setUserStatus,
  type CreateUserRequest,
  type UserResponse,
} from "../api/users";

const emptyForm: CreateUserRequest = {
  username: "",
  password: "",
  fullName: "",
  email: "",
  phone: "",
  role: "FIELD_AGENT",
  isActive: true,
};
const assignable = new Set(["FIELD_AGENT", "SALES_MANAGER"]);

export default function Users() {
  useI18n();
  const { query, update } = useListQuery();
  const {
    items: users,
    setItems: setUsers,
    data,
    loading,
    error: listError,
    reload,
  } = usePagedCollection<UserResponse>("/users", query, (page) =>
    update({ page }),
  );
  const [selected, setSelected] = useState<UserResponse | null>(null);
  const [form, setForm] = useState<CreateUserRequest>(emptyForm);
  const [creating, setCreating] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const created = await createUser(form);
      setSelected(created);
      reload();
      setForm(emptyForm);
      setCreating(false);
    } catch (err) {
      setError(apiErrorMessage(err, t("Failed to create user.")));
    } finally {
      setBusy(false);
    }
  };
  const toggleStatus = async (user: UserResponse) => {
    setBusy(true);
    setError(null);
    try {
      const updated = await setUserStatus(user.userId, !user.isActive);
      setUsers((current) =>
        current.map((item) =>
          item.userId === updated.userId ? updated : item,
        ),
      );
      setSelected((current) =>
        current?.userId === updated.userId ? updated : current,
      );
      reload();
    } catch (err) {
      setError(apiErrorMessage(err, t("Failed to update user status.")));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="page-users min-h-[60vh] bg-lt-bg">
      <main className="mx-auto max-w-7xl px-5 pb-16 pt-8">
        <PageHeader
          eyebrow={t("Organization administration")}
          title={t("Users & access")}
          description={t(
            "Manage your team, account status and access to stores.",
          )}
          actions={
            <Button
              type="button"
              variant={creating ? "secondary" : "primary"}
              onClick={() => setCreating((value) => !value)}
            >
              {t(creating ? "Cancel" : "Add user")}
            </Button>
          }
        />
        <ListTools
          search={query.search || ""}
          onSearch={(search) => update({ search })}
          sort={query.sort || "newest"}
          onSort={(sort) => update({ sort })}
          placeholder={t("Search users…")}
        >
          <select
            aria-label={t("User status")}
            value={query.status || ""}
            onChange={(event) => update({ status: event.target.value })}
          >
            <option value="">{t("All statuses")}</option>
            <option value="ACTIVE">{t("Active")}</option>
            <option value="INACTIVE">{t("Inactive")}</option>
          </select>
        </ListTools>
        {(error || listError) && (
          <Alert className="mt-6 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            {error || listError}
          </Alert>
        )}
        {creating && (
          <UserForm
            form={form}
            onChange={setForm}
            onSubmit={submit}
            busy={busy}
          />
        )}
        <div className="mt-8 grid gap-6 lg:grid-cols-[1.1fr_.9fr]">
          <section className="space-y-3">
            {loading && <Skeleton />}
            {!loading && !users.length && !error && !listError && (
              <EmptyState
                title={t("Make room for your team.")}
                description={t(
                  "Add a user to start managing accounts and store access.",
                )}
              />
            )}
            {!loading &&
              users.map((user) => (
                <Button
                  key={user.userId}
                  aria-pressed={selected?.userId === user.userId}
                  onClick={() => setSelected(user)}
                  className={`lt-card w-full p-5 text-left ${selected?.userId === user.userId ? "ring-2 ring-brand/30" : ""}`}
                >
                  <div className="flex flex-wrap justify-between gap-3">
                    <div>
                      <p className="font-medium text-lt-text">
                        {user.fullName}
                      </p>
                      <p className="mt-1 break-all text-sm text-lt-muted">
                        {user.username} · {user.email}
                      </p>
                    </div>
                    <span className="text-xs font-semibold text-lt-muted">
                      {t(user.role)}
                    </span>
                  </div>
                  <p
                    className={`mt-3 text-xs ${user.isActive ? "text-green-700" : "text-amber-700"}`}
                  >
                    {user.isActive ? t("ACTIVE") : t("INACTIVE")}
                  </p>
                </Button>
              ))}
          </section>
          <aside className="lt-card h-fit p-6">
            {selected ? (
              <>
                <h2 className="text-xl font-semibold text-lt-text">
                  {selected.fullName}
                </h2>
                <p className="mt-2 text-sm text-lt-muted">{t(selected.role)}</p>
                <Button
                  disabled={busy}
                  onClick={() => void toggleStatus(selected)}
                  className="mt-5 rounded-full border border-lt-border px-4 py-2 text-sm"
                >
                  {selected.isActive
                    ? t("Deactivate user")
                    : t("Reactivate user")}
                </Button>
                {assignable.has(selected.role) ? (
                  <StoreAssignments
                    key={selected.userId}
                    user={selected}
                    disabled={busy}
                  />
                ) : (
                  <p className="mt-7 text-sm text-lt-muted">
                    {t("This role does not use store assignments.")}
                  </p>
                )}
              </>
            ) : (
              <p className="text-sm text-lt-muted">
                {t("Select a user to manage status and store access.")}
              </p>
            )}
          </aside>
        </div>
        <Pagination
          data={data}
          loading={loading}
          onPage={(page) => update({ page })}
          onSize={(size) => update({ size })}
        />
      </main>
    </div>
  );
}
