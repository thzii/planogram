import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import Pagination from "../components/ui/Pagination";
import ListTools from "../components/ui/ListTools";
import Skeleton from "../components/ui/Skeleton";
import useListQuery from "../hooks/useListQuery";
import usePagedCollection from "../hooks/usePagedCollection";
import EmptyState from "../components/ui/EmptyState";
import PageHeader from "../components/ui/PageHeader";
import Field from "../components/ui/Field";
import { useFeedback } from "../components/feedback/feedbackContext";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import { useState } from "react";
import { apiErrorMessage } from "../api/errors";
import {
  approveRegistration,
  createOrganization,
  rejectRegistration,
  updateOrganization,
  type OrganizationRequest,
  type OrganizationResponse,
  type RegistrationResponse,
} from "../api/organizations";

const empty: OrganizationRequest = {
  orgName: "",
  contactName: "",
  contactEmail: "",
  contactPhone: "",
  subscriptionPlan: "TRIAL",
};

export default function SystemConsole() {
  useI18n();
  const { confirm, prompt, notify } = useFeedback();
  const { query, update, tab: rawTab } = useListQuery();
  const tab = rawTab === "requests" ? "requests" : "organizations";
  const setTab = (tab: string) => update({ tab, status: "" });
  const {
    items,
    data,
    loading,
    error: listError,
    reload,
  } = usePagedCollection<OrganizationResponse | RegistrationResponse>(
    tab === "organizations"
      ? "/system/organizations"
      : "/system/organization-registrations",
    query,
    (page) => update({ page }),
  );
  const organizations = (
    tab === "organizations" ? items : []
  ) as OrganizationResponse[];
  const requests = (tab === "requests" ? items : []) as RegistrationResponse[];
  const [creating, setCreating] = useState(false);
  const [form, setForm] = useState(empty);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const create = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await createOrganization(form);

      reload();
      setForm(empty);
      setCreating(false);
      notify(t("Organization created."));
    } catch (x) {
      setError(apiErrorMessage(x, t("Could not create organization.")));
    } finally {
      setBusy(false);
    }
  };
  const change = async (
    org: OrganizationResponse,
    patch: Partial<OrganizationResponse>,
  ) => {
    setBusy(true);
    setError(null);
    try {
      await updateOrganization({ ...org, ...patch });

      reload();
    } catch (x) {
      setError(apiErrorMessage(x, t("Could not update organization.")));
    } finally {
      setBusy(false);
    }
  };
  const approve = async (r: RegistrationResponse) => {
    if (
      busy ||
      !(await confirm({
        title: t("Approve organization?"),
        description: t("Approve {value0} and create its first administrator.", {
          value0: r.orgName,
        }),
        confirmLabel: t("Approve & invite"),
      }))
    )
      return;
    setBusy(true);
    setError(null);
    try {
      await approveRegistration(r.registrationId);

      reload();
      notify(t("Registration approved."));
    } catch (x) {
      setError(apiErrorMessage(x, t("Could not approve registration.")));
    } finally {
      setBusy(false);
    }
  };
  const reject = async (r: RegistrationResponse) => {
    if (busy) return;
    const reason = await prompt({
      title: t("Reject registration?"),
      description: t(
        "Reject the registration request for {value0}. You can include a reason for this decision.",
        { value0: r.orgName },
      ),
      inputLabel: t("Reason for rejection"),
      confirmLabel: t("Reject request"),
      danger: true,
    });
    if (reason === null) return;
    setBusy(true);
    setError(null);
    try {
      await rejectRegistration(r.registrationId, reason);

      reload();
    } catch (x) {
      setError(apiErrorMessage(x, t("Could not reject registration.")));
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="page-systemconsole min-h-[60vh] bg-lt-bg">
      <main className="mx-auto max-w-7xl px-5 pb-16 pt-8">
        <PageHeader
          eyebrow={t("System administration")}
          title={t("Platform organizations")}
          description={t(
            "Manage organizations, subscriptions and registration requests.",
          )}
          actions={
            <Button
              type="button"
              variant={creating ? "secondary" : "primary"}
              onClick={() => setCreating((value) => !value)}
            >
              {t(creating ? "Cancel" : "Add organization")}
            </Button>
          }
        />
        {(error || listError) && (
          <Alert className="mt-6 rounded-xl bg-red-50 p-4 text-sm text-red-700">
            {error || listError}
          </Alert>
        )}
        {creating && (
          <form
            onSubmit={create}
            className="lt-card mt-6 grid gap-4 p-6 md:grid-cols-2"
          >
            <Field
              required
              label={t("Organization name")}
              value={form.orgName}
              onChange={(orgName) => setForm({ ...form, orgName })}
            />
            <Field
              required
              label={t("Administrator name")}
              value={form.contactName}
              onChange={(contactName) => setForm({ ...form, contactName })}
            />
            <Field
              required
              label={t("Administrator email")}
              type="email"
              value={form.contactEmail}
              onChange={(contactEmail) => setForm({ ...form, contactEmail })}
            />
            <Field
              label={t("Phone")}
              required={false}
              value={form.contactPhone}
              onChange={(contactPhone) => setForm({ ...form, contactPhone })}
            />
            <label className="text-sm text-lt-muted">
              {t("Plan")}
              <select
                value={form.subscriptionPlan}
                onChange={(e) =>
                  setForm({
                    ...form,
                    subscriptionPlan: e.target
                      .value as OrganizationRequest["subscriptionPlan"],
                  })
                }
                className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3"
              >
                <option value="TRIAL">{t("TRIAL")}</option>
                <option value="PREMIUM">{t("PREMIUM")}</option>
              </select>
            </label>
            <Button
              disabled={busy}
              className="self-end rounded-full bg-brand px-5 py-3 text-sm text-white disabled:opacity-50"
            >
              {t("Create and invite administrator")}
            </Button>
          </form>
        )}
        <div className="mt-8 flex gap-2">
          <Tab
            active={tab === "organizations"}
            onClick={() => setTab("organizations")}
          >
            {t("Organizations")}
          </Tab>
          <Tab active={tab === "requests"} onClick={() => setTab("requests")}>
            {t("Registration requests")}
          </Tab>
        </div>
        <ListTools
          search={query.search || ""}
          onSearch={(search) => update({ search })}
          sort={query.sort || "newest"}
          onSort={(sort) => update({ sort })}
          placeholder={t("Search organizations or contacts…")}
        >
          <select
            aria-label={t("Filter by status")}
            value={query.status || ""}
            onChange={(event) => update({ status: event.target.value })}
          >
            <option value="">{t("All statuses")}</option>
            {(tab === "organizations"
              ? ["ACTIVE", "INACTIVE", "SUSPENDED"]
              : ["PENDING", "APPROVED", "REJECTED"]
            ).map((status) => (
              <option key={status} value={status}>
                {t(status)}
              </option>
            ))}
          </select>
        </ListTools>
        {loading && <Skeleton />}
        {!loading &&
          (tab === "organizations" ? (
            <div className="mt-5 overflow-x-auto rounded-2xl border border-lt-border bg-white">
              <table className="w-full min-w-[900px] text-left text-sm">
                <thead className="border-b border-lt-border bg-gray-50 text-xs uppercase text-lt-muted">
                  <tr>
                    <th className="p-4">{t("Organization")}</th>
                    <th>{t("Contact")}</th>
                    <th>{t("Users")}</th>
                    <th>{t("Plan")}</th>
                    <th>{t("Status")}</th>
                  </tr>
                </thead>
                <tbody>
                  {!organizations.length && (
                    <tr>
                      <td colSpan={5}>
                        <EmptyState
                          title={t("Room for a new organization.")}
                          description={t(
                            "Add an organization or review an incoming registration to begin.",
                          )}
                        />
                      </td>
                    </tr>
                  )}
                  {organizations.map((o) => (
                    <tr key={o.orgId} className="border-b border-lt-border/70">
                      <td className="p-4">
                        <p className="font-medium text-lt-text">{o.orgName}</p>
                        <p className="text-xs text-lt-muted">{o.orgId}</p>
                      </td>
                      <td>
                        <p>{o.contactName}</p>
                        <p className="text-xs text-lt-muted">
                          {o.contactEmail}
                        </p>
                      </td>
                      <td>{o.userCount}</td>
                      <td>
                        <select
                          disabled={busy}
                          value={o.subscriptionPlan}
                          onChange={(e) =>
                            void change(o, {
                              subscriptionPlan: e.target
                                .value as OrganizationResponse["subscriptionPlan"],
                            })
                          }
                          className="rounded-lg border border-lt-border p-2"
                        >
                          <option value="TRIAL">{t("TRIAL")}</option>
                          <option value="PREMIUM">{t("PREMIUM")}</option>
                        </select>
                      </td>
                      <td>
                        <select
                          disabled={busy}
                          value={o.status}
                          onChange={(e) =>
                            void change(o, {
                              status: e.target
                                .value as OrganizationResponse["status"],
                            })
                          }
                          className="rounded-lg border border-lt-border p-2"
                        >
                          <option value="ACTIVE">{t("ACTIVE")}</option>
                          <option value="INACTIVE">{t("INACTIVE")}</option>
                          <option value="SUSPENDED">{t("SUSPENDED")}</option>
                        </select>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="mt-5 space-y-3">
              {requests.map((r) => (
                <article
                  key={r.registrationId}
                  className="lt-card flex flex-wrap items-center justify-between gap-5 p-5"
                >
                  <div>
                    <div className="flex items-center gap-3">
                      <h2 className="font-semibold text-lt-text">
                        {r.orgName}
                      </h2>
                      <span className="rounded-full bg-gray-100 px-2 py-1 text-[10px] font-semibold">
                        {t(r.status)}
                      </span>
                    </div>
                    <p className="mt-2 text-sm text-lt-muted">
                      {r.contactName} · {r.contactEmail} · {t(r.requestedPlan)}
                    </p>
                    {r.rejectionReason && (
                      <p className="mt-2 text-xs text-red-700">
                        {r.rejectionReason}
                      </p>
                    )}
                  </div>
                  {r.status === "PENDING" && (
                    <div className="flex gap-2">
                      <Button
                        disabled={busy}
                        onClick={() => void reject(r)}
                        className="rounded-full border border-lt-border px-4 py-2 text-sm"
                      >
                        {t("Reject")}
                      </Button>
                      <Button
                        disabled={busy}
                        onClick={() => void approve(r)}
                        className="rounded-full bg-brand px-4 py-2 text-sm text-white"
                      >
                        {t("Approve & invite")}
                      </Button>
                    </div>
                  )}
                </article>
              ))}
              {requests.length === 0 && (
                <p className="lt-card p-8 text-center text-lt-muted">
                  {t("No registration requests yet.")}
                </p>
              )}
            </div>
          ))}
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
function Tab({
  active,
  onClick,
  children,
}: {
  active: boolean;
  onClick: () => void;
  children: React.ReactNode;
}) {
  useI18n();
  return (
    <Button
      onClick={onClick}
      className={`rounded-full px-4 py-2 text-sm ${active ? "bg-brand text-white" : "border border-lt-border bg-white text-lt-muted"}`}
    >
      {children}
    </Button>
  );
}
