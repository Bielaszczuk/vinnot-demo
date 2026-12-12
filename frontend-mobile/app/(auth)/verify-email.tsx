import { useLocalSearchParams, useRouter } from "expo-router";
import { VerifyEmailStatusScreen } from "@/presentation/features/auth";

export default function VerifyEmailScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ token?: string }>();
  const token = typeof params.token === "string" ? params.token : "";
  // A second link opened over this screen starts over with its own token.
  return <VerifyEmailStatusScreen key={token} token={token} onBackToLogin={() => router.replace("/(auth)/login")} />;
}
