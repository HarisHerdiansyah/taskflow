"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2, Loader2, XCircle } from "lucide-react";
import { ResendVerificationForm } from "@/components/auth";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { verifyEmail } from "@/lib/api/generated";
import type { ApiResponseVoid } from "@/lib/api/generated/types.gen";
import { apiClient } from "@/lib/api/client";

type VerificationState =
  | { status: "verifying" }
  | { status: "verified" }
  | { status: "failed"; message: string };

// Deduplicate token verification calls across React StrictMode remounts.
const verificationRequests = new Map<string, Promise<VerificationState>>();

function verifyTokenOnce(token: string): Promise<VerificationState> {
  const existing = verificationRequests.get(token);
  if (existing) {
    return existing;
  }

  const request = (async (): Promise<VerificationState> => {
    try {
      const { error } = await verifyEmail({
        client: apiClient,
        body: { token },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        return {
          status: "failed",
          message:
            apiError?.message ??
            "This verification link is invalid or has expired.",
        };
      }

      return { status: "verified" };
    } catch {
      return {
        status: "failed",
        message: "Unable to reach the server. Please try again.",
      };
    }
  })();

  verificationRequests.set(token, request);
  return request;
}

function VerifyLoadingCard() {
  return (
    <Card className="w-full max-w-md">
      <CardHeader className="justify-items-center gap-2 text-center">
        <Loader2 className="h-12 w-12 animate-spin text-muted-foreground" />
        <CardTitle>Verifying Email</CardTitle>
        <CardDescription>
          Please wait while we verify your email address.
        </CardDescription>
      </CardHeader>
    </Card>
  );
}

function VerifySuccessCard() {
  return (
    <Card className="w-full max-w-md">
      <CardHeader className="justify-items-center gap-2 text-center">
        <CheckCircle2 className="h-12 w-12 text-emerald-600" />
        <CardTitle>Email Verified</CardTitle>
        <CardDescription>
          Your email address has been verified. You can now log in to your
          account.
        </CardDescription>
      </CardHeader>
      <CardFooter>
        <Button asChild className="w-full">
          <Link href="/auth">Go to Login</Link>
        </Button>
      </CardFooter>
    </Card>
  );
}

function VerifyFailedCard({ message }: { message: string }) {
  const [resent, setResent] = useState(false);

  return (
    <Card className="w-full max-w-md">
      <CardHeader className="justify-items-center gap-2 text-center">
        <XCircle className="h-12 w-12 text-destructive" />
        <CardTitle>Verification Failed</CardTitle>
        <CardDescription>{message}</CardDescription>
      </CardHeader>
      <CardContent>
        {resent ? (
          <p className="text-center text-sm text-muted-foreground">
            A new verification link has been sent. Please check your inbox.
          </p>
        ) : (
          <ResendVerificationForm onSuccess={() => setResent(true)} />
        )}
      </CardContent>
      <CardFooter>
        <Button asChild variant="outline" className="w-full">
          <Link href="/auth">Go to Login</Link>
        </Button>
      </CardFooter>
    </Card>
  );
}

function VerifyEmailContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token");
  const [state, setState] = useState<VerificationState>(() =>
    token
      ? { status: "verifying" }
      : {
          status: "failed",
          message:
            "Verification token is missing. Enter your credentials to request a new link.",
        },
  );

  useEffect(() => {
    if (!token) return;

    let active = true;

    verifyTokenOnce(token).then((result) => {
      if (active) {
        setState(result);
      }
    });

    return () => {
      active = false;
    };
  }, [token]);

  if (state.status === "verifying") {
    return <VerifyLoadingCard />;
  }

  if (state.status === "verified") {
    return <VerifySuccessCard />;
  }

  return <VerifyFailedCard message={state.message} />;
}

export default function VerifyEmailPage() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4 dark:bg-slate-900">
      <Suspense fallback={<VerifyLoadingCard />}>
        <VerifyEmailContent />
      </Suspense>
    </div>
  );
}
