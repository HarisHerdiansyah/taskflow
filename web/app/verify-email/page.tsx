import Link from "next/link";
import { CheckCircle2, XCircle } from "lucide-react";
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

// TODO: Replace with real verification API state from POST /api/auth/verify-email.
const IS_VERIFIED = true;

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

function VerifyFailedCard() {
  return (
    <Card className="w-full max-w-md">
      <CardHeader className="justify-items-center gap-2 text-center">
        <XCircle className="h-12 w-12 text-destructive" />
        <CardTitle>Verification Failed</CardTitle>
        <CardDescription>
          This verification link is invalid or has expired. Enter your
          credentials to request a new link.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <ResendVerificationForm />
      </CardContent>
      <CardFooter>
        <Button asChild variant="outline" className="w-full">
          <Link href="/auth">Go to Login</Link>
        </Button>
      </CardFooter>
    </Card>
  );
}

export default function VerifyEmailPage() {
  const isVerified = IS_VERIFIED;

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4 dark:bg-slate-900">
      {isVerified ? <VerifySuccessCard /> : <VerifyFailedCard />}
    </div>
  );
}
