import type { ReactNode } from "react";
import AuthProvider from "../auth/AuthProvider";
import FeedbackProvider from "../components/feedback/FeedbackProvider";
import LocaleEffects from "../i18n/LocaleEffects";

export default function AppProviders({ children }: { children: ReactNode }) {
  return (
    <AuthProvider>
      <FeedbackProvider>
        <LocaleEffects />
        {children}
      </FeedbackProvider>
    </AuthProvider>
  );
}
