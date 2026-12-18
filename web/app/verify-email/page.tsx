"use client";

import { Suspense, useState } from "react";
import { useQuery } from "@tanstack/react-query";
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
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";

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

  const { isPending, isError, isSuccess, error } = useQuery({
    queryKey: ["verify-email", token],
    queryFn: async () => {
      const { data } = await verifyEmail({
        client: apiClient,
        body: { token: token! },
        throwOnError: true,
      });
      return data;
    },
    enabled: Boolean(token),
    retry: false,
    staleTime: Infinity,
    gcTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });

  if (!token) {
    return (
      <VerifyFailedCard message="Verification token is missing. Enter your credentials to request a new link." />
    );
  }

  if (isPending) {
    return <VerifyLoadingCard />;
  }

  if (isSuccess) {
    return <VerifySuccessCard />;
  }

  const message = isError
    ? getApiErrorMessage(
        error,
        "This verification link is invalid or has expired.",
      )
    : "This verification link is invalid or has expired.";

  return <VerifyFailedCard message={message} />;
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
