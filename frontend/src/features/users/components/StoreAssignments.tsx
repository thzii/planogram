import { useState } from "react";
import {
  CheckCircle2,
  LoaderCircle,
  MapPin,
  Search,
  Store,
} from "lucide-react";
import type { UserResponse } from "../../../api/users";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import Checkbox from "../../../components/ui/Checkbox";
import { useI18n } from "../../../i18n/useI18n";
import useStoreAssignments from "../hooks/useStoreAssignments";

type Filter = "all" | "assigned" | "unassigned";

/** Mount with key={user.userId} so selection and pending requests belong to one user. */
export default function StoreAssignments({
  user,
  disabled = false,
}: {
  user: UserResponse;
  disabled?: boolean;
}) {
  const { t, locale } = useI18n();
  const [search, setSearch] = useState("");
  const [filter, setFilter] = useState<Filter>("all");
  const assignments = useStoreAssignments(user.userId);
  const {
    stores,
    assignedIds,
    loading,
    loadError,
    saveError,
    savingId,
    message,
  } = assignments;
  const searchText = search.trim().toLocaleLowerCase(locale);
  const visible = stores.filter((store) => {
    const assigned = assignedIds.has(store.storeId);
    if (filter === "assigned" && !assigned) return false;
    if (filter === "unassigned" && assigned) return false;
    return [store.storeName, store.storeCode, store.address, store.region].some(
      (value) => value?.toLocaleLowerCase(locale).includes(searchText),
    );
  });

  return (
    <section className="store-assignments" aria-label={t("Store assignments")}>
      <div className="store-assignments-heading">
        <span className="store-assignments-icon">
          <Store aria-hidden="true" />
        </span>
        <div>
          <h3>{t("Store assignments")}</h3>
          <p>{t("Only active assignments grant operational access.")}</p>
        </div>
        {!loading && !loadError && (
          <span className="store-assignments-count">
            {t("{count} assigned", { count: assignedIds.size })}
          </span>
        )}
      </div>

      {!user.isActive && (
        <Alert tone="info">
          {t("Reactivate this user to grant new store access.")}
        </Alert>
      )}
      {loading ? (
        <div className="store-assignments-loading" role="status">
          <LoaderCircle aria-hidden="true" className="h-4 w-4 animate-spin" />
          {t("Loading store assignments…")}
        </div>
      ) : loadError ? (
        <div className="space-y-3">
          <Alert>{loadError}</Alert>
          <Button
            type="button"
            variant="secondary"
            onClick={assignments.reload}
          >
            {t("Try again")}
          </Button>
        </div>
      ) : stores.length === 0 ? (
        <p className="store-assignments-empty">
          {t("Create a store before assigning access to your team.")}
        </p>
      ) : (
        <>
          <label className="store-assignments-search">
            <Search aria-hidden="true" />
            <span className="sr-only">{t("Search store assignments")}</span>
            <input
              type="search"
              value={search}
              placeholder={t("Find a store by name, code or address…")}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
          <div
            className="store-assignments-filters"
            role="group"
            aria-label={t("Filter store assignments")}
          >
            {(
              [
                ["all", "All stores"],
                ["assigned", "Assigned"],
                ["unassigned", "Unassigned"],
              ] as const
            ).map(([value, label]) => (
              <Button
                type="button"
                key={value}
                aria-pressed={filter === value}
                onClick={() => setFilter(value)}
              >
                {t(label)}
              </Button>
            ))}
          </div>
          <div className="store-assignments-list" aria-busy={Boolean(savingId)}>
            {visible.map((store) => {
              const checked = assignedIds.has(store.storeId);
              const inactive = store.isActive !== true;
              return (
                <Checkbox
                  key={store.storeId}
                  checked={checked}
                  disabled={
                    disabled ||
                    Boolean(savingId) ||
                    (!checked && (inactive || !user.isActive))
                  }
                  onChange={() => void assignments.toggle(store)}
                  label={
                    <span className="store-assignment-title">
                      <span className="store-assignment-name">
                        {store.storeName || store.storeCode}
                      </span>
                      {savingId === store.storeId && (
                        <LoaderCircle
                          aria-hidden="true"
                          className="h-4 w-4 shrink-0 animate-spin"
                        />
                      )}
                      {inactive && (
                        <span className="store-assignment-inactive">
                          {t("Inactive")}
                        </span>
                      )}
                    </span>
                  }
                  description={
                    <>
                      {store.storeCode && (
                        <span className="store-assignment-code">
                          {store.storeCode}
                        </span>
                      )}
                      {(store.address || store.region) && (
                        <span className="store-assignment-address">
                          <MapPin aria-hidden="true" />
                          {store.address || store.region}
                        </span>
                      )}
                    </>
                  }
                />
              );
            })}
            {visible.length === 0 && (
              <p className="store-assignments-empty">
                {t("No stores match this filter.")}
              </p>
            )}
          </div>
          {saveError && <Alert>{saveError}</Alert>}
          <p
            className="store-assignments-status"
            role="status"
            aria-live="polite"
          >
            {savingId ? (
              <>
                <LoaderCircle
                  aria-hidden="true"
                  className="h-3.5 w-3.5 animate-spin"
                />
                {t("Saving store access…")}
              </>
            ) : message ? (
              <>
                <CheckCircle2 aria-hidden="true" />
                {t(message)}
              </>
            ) : (
              t("Changes are saved automatically.")
            )}
          </p>
        </>
      )}
    </section>
  );
}
