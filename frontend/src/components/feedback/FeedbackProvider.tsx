import { CircleAlert, CircleCheck, Info, ShieldAlert, X } from "lucide-react";
import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { useLocation } from "react-router-dom";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import Button from "../ui/Button";
import Field from "../ui/Field";
import Modal from "../ui/Modal";
import {
  FeedbackContext,
  type DialogOptions,
  type Notice,
} from "./feedbackContext";

type Pending = {
  locationKey: string;
  options: DialogOptions;
  input: boolean;
  resolve: (value: string | null) => void;
};
export default function FeedbackProvider({
  children,
}: {
  children: ReactNode;
}) {
  useI18n();
  const { key: locationKey } = useLocation();
  const [dialogState, setDialog] = useState<Pending | null>(null);
  const dialog = dialogState?.locationKey === locationKey ? dialogState : null;
  const pending = useRef<Pending | null>(null);
  const [value, setValue] = useState("");
  const [notices, setNotices] = useState<Notice[]>([]);
  const timers = useRef(new Map<number, ReturnType<typeof setTimeout>>());
  const nextId = useRef(0);
  const dismiss = useCallback((id: number) => {
    clearTimeout(timers.current.get(id));
    timers.current.delete(id);
    setNotices((current) => current.filter((notice) => notice.id !== id));
  }, []);
  const notify = useCallback(
    (message: string, tone: Notice["tone"] = "success") => {
      const id = ++nextId.current;
      setNotices((current) => [...current, { id, message, tone }]);
      if (tone !== "error")
        timers.current.set(
          id,
          setTimeout(() => dismiss(id), 7000),
        );
    },
    [dismiss],
  );
  const ask = useCallback(
    (options: DialogOptions, input: boolean) =>
      new Promise<string | null>((resolve) => {
        if (pending.current) {
          resolve(null);
          return;
        }
        const request = { options, input, resolve, locationKey };
        pending.current = request;
        setValue("");
        setDialog(request);
      }),
    [locationKey],
  );
  const finish = (result: string | null) => {
    const request = pending.current;
    pending.current = null;
    setDialog(null);
    request?.resolve(result);
  };
  useEffect(
    () => () => {
      pending.current?.resolve(null);
      pending.current = null;
      for (const timer of timers.current.values()) clearTimeout(timer);
      timers.current.clear();
    },
    [],
  );
  useEffect(() => {
    if (pending.current && pending.current.locationKey !== locationKey) {
      pending.current.resolve(null);
      pending.current = null;
    }
  }, [locationKey]);
  const invalid =
    Boolean(dialog?.options.match && value.trim() !== dialog.options.match) ||
    Boolean(dialog?.options.inputRequired && !value.trim());
  return (
    <FeedbackContext.Provider
      value={{
        notify,
        confirm: async (options) => (await ask(options, false)) !== null,
        prompt: (options) => ask(options, true),
      }}
    >
      {children}
      <div className="toast-region" aria-label={t("Notifications")}>
        {notices.map((notice) => {
          const Icon =
            notice.tone === "success"
              ? CircleCheck
              : notice.tone === "error"
                ? CircleAlert
                : Info;
          return (
            <div
              key={notice.id}
              role={notice.tone === "error" ? "alert" : "status"}
              className={`toast toast--${notice.tone}`}
            >
              <Icon className="mt-0.5 h-5 w-5 shrink-0" />
              <p className="flex-1 text-sm leading-6 text-lt-text">
                {t(notice.message)}
              </p>
              <button
                type="button"
                aria-label={t("Dismiss notification")}
                onClick={() => dismiss(notice.id)}
                className="rounded-md p-1 text-lt-muted"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          );
        })}
      </div>
      {dialog && (
        <Modal
          title={dialog.options.title}
          description={dialog.options.description}
          onClose={() => finish(null)}
          footer={
            <>
              <Button
                type="button"
                variant="secondary"
                onClick={() => finish(null)}
              >
                {t("Cancel")}
              </Button>
              <Button
                type="submit"
                form="feedback-dialog"
                variant={dialog.options.danger ? "danger" : "primary"}
                disabled={invalid}
              >
                {t(dialog.options.confirmLabel || "Confirm")}
              </Button>
            </>
          }
        >
          <form
            id="feedback-dialog"
            onSubmit={(event) => {
              event.preventDefault();
              if (!invalid) finish(dialog.input ? value.trim() : "confirmed");
            }}
          >
            {dialog.options.danger && (
              <div className="mb-4 flex items-center gap-2 text-sm font-medium text-red-700">
                <ShieldAlert className="h-4 w-4" />
                {t("Review this action before continuing.")}
              </div>
            )}
            {dialog.input && (
              <Field
                data-autofocus
                label={dialog.options.inputLabel || "Reason"}
                value={value}
                onChange={setValue}
                required={dialog.options.inputRequired}
                hint={
                  dialog.options.match
                    ? t("Enter {value0} exactly to continue.", {
                        value0: dialog.options.match,
                      })
                    : t("Optional. This will be included in the review.")
                }
              />
            )}
          </form>
        </Modal>
      )}
    </FeedbackContext.Provider>
  );
}
