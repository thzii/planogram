import { createContext, useContext } from "react";
export type DialogOptions = {
  title: string;
  description: string;
  confirmLabel?: string;
  danger?: boolean;
  inputLabel?: string;
  inputRequired?: boolean;
  match?: string;
};
export type Notice = {
  id: number;
  message: string;
  tone: "success" | "error" | "info";
};
export type Feedback = {
  confirm: (options: DialogOptions) => Promise<boolean>;
  prompt: (options: DialogOptions) => Promise<string | null>;
  notify: (message: string, tone?: Notice["tone"]) => void;
};
export const FeedbackContext = createContext<Feedback | null>(null);
export function useFeedback() {
  const value = useContext(FeedbackContext);
  if (!value) throw new Error("useFeedback requires FeedbackProvider");
  return value;
}
