import { useLocalSearchParams, useRouter } from "expo-router";
import { RegistrationPendingStatusScreen } from "@/presentation/features/auth";

export default function RegistrationPendingScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ email?: string }>();
  // Signing in with a username gives no email: the person types the one the link goes to.
  const knownEmail = typeof params.email === "string" ? params.email : "";
  return (
    <RegistrationPendingStatusScreen knownEmail={knownEmail} onBackToLogin={() => router.replace("/(auth)/login")} />
  );
}
