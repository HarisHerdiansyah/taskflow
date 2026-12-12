"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { Loader2 } from "lucide-react";
import { ensureSession } from "@/lib/api/client";

type AuthStatus = "checking" | "authenticated" | "unauthenticated";

interface AuthProviderProps {
  children: React.ReactNode;
}

/**
 * Guards private routes on the client by verifying or refreshing the session
 * before rendering protected children.
 */
export default function AuthProvider({ children }: AuthProviderProps) {
  const router = useRouter();
  const [status, setStatus] = useState<AuthStatus>("checking");

  useEffect(() => {
    let active = true;

    async function verifySession() {
      const authenticated = await ensureSession();
      if (!active) return;

      if (authenticated) {
        setStatus("authenticated");
        return;
      }

      setStatus("unauthenticated");
      router.replace("/auth");
    }

    verifySession();

    return () => {
      active = false;
    };
  }, [router]);

  if (status === "checking") {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
      </div>
    );
  }

  if (status === "unauthenticated") {
    return null;
  }

  return <>{children}</>;
}

