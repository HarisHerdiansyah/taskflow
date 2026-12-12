"use client";

import { Suspense } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { ForgotPasswordForm, ResetPasswordForm } from "@/components/auth";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";

function ForgotPasswordContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token");
  const isResetMode = Boolean(token);

  return (
    <Card className="w-full max-w-md">
      <CardHeader>
        <CardTitle>
          {isResetMode ? "Reset Password" : "Forgot Password"}
        </CardTitle>
        <CardDescription>
          {isResetMode
            ? "Choose a new password for your account."
            : "Enter your email to receive a password reset link."}
        </CardDescription>
      </CardHeader>
      <CardContent>
        {token ? <ResetPasswordForm token={token} /> : <ForgotPasswordForm />}
      </CardContent>
      <CardFooter>
        <Link
          href="/auth"
          className="text-sm text-muted-foreground hover:underline"
        >
          Back to login
        </Link>
      </CardFooter>
    </Card>
  );
}

export default function ForgotPasswordPage() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4 dark:bg-slate-900">
      <Suspense>
        <ForgotPasswordContent />
      </Suspense>
    </div>
  );
}
