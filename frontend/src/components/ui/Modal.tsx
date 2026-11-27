import { X } from "lucide-react";
import {
  useEffect,
  useEffectEvent,
  useId,
  useRef,
  type ReactNode,
} from "react";
import { createPortal } from "react-dom";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import Button from "./Button";

export default function Modal({
  title,
  description,
  children,
  footer,
  onClose,
  busy = false,
}: {
  title: string;
  description?: string;
  children?: ReactNode;
  footer?: ReactNode;
  onClose: () => void;
  busy?: boolean;
}) {
  useI18n();
  const titleId = useId();
  const descriptionId = useId();
  const dialog = useRef<HTMLDivElement>(null);
  const closeOnEscape = useEffectEvent(() => {
    if (!busy) onClose();
  });
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null;
    const overflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const panel = dialog.current!;
    const focusable = () =>
      Array.from(
        panel.querySelectorAll<HTMLElement>(
          'button:not(:disabled), a[href], input:not(:disabled), textarea:not(:disabled), select:not(:disabled), [tabindex="0"]',
        ),
      ).filter((element) => element.getClientRects().length > 0);
    (
      panel.querySelector<HTMLElement>("[data-autofocus]") ||
      focusable()[0] ||
      panel
    ).focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        closeOnEscape();
      }
      if (event.key === "Tab") {
        const elements = focusable();
        const first = elements[0];
        const last = elements.at(-1);
        if (!first) {
          event.preventDefault();
          panel.focus();
        } else if (
          event.shiftKey &&
          (document.activeElement === first ||
            !panel.contains(document.activeElement))
        ) {
          event.preventDefault();
          last?.focus();
        } else if (
          !event.shiftKey &&
          (document.activeElement === last ||
            !panel.contains(document.activeElement))
        ) {
          event.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener("keydown", onKey);
    return () => {
      document.body.style.overflow = overflow;
      document.removeEventListener("keydown", onKey);
      if (previous?.isConnected) previous.focus();
    };
  }, []);
  return createPortal(
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !busy) onClose();
      }}
    >
      <div
        ref={dialog}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={description ? descriptionId : undefined}
        className="modal-panel"
      >
        <div className="flex items-start justify-between gap-5">
          <div>
            <h2 id={titleId} className="text-xl font-semibold text-lt-text">
              {t(title)}
            </h2>
            {description && (
              <p
                id={descriptionId}
                className="mt-3 text-sm leading-6 text-lt-muted"
              >
                {t(description)}
              </p>
            )}
          </div>
          <Button
            type="button"
            variant="ghost"
            disabled={busy}
            onClick={onClose}
            aria-label={t("Close dialog")}
            className="shrink-0 p-2"
          >
            <X className="h-5 w-5" />
          </Button>
        </div>
        {children && <div className="mt-6">{children}</div>}
        {footer && (
          <div className="mt-7 flex flex-wrap justify-end gap-3 border-t border-lt-border pt-5">
            {footer}
          </div>
        )}
      </div>
    </div>,
    document.body,
  );
}
