"use client";

import { use, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { ensureSession } from "@/lib/api/client";

// TODO: Replace with real invitation query by token.
const MOCK_INVITATION = {
  projectName: "MEA Project",
  inviter: "Jane Smith",
  email: "invitee@example.com",
  role: "MEMBER" as const,
  status: "PENDING" as "PENDING" | "ACCEPTED" | "DECLINED" | "EXPIRED",
};

export default function InvitationPage({
  params,
}: {
  params: Promise<{ token: string }>;
}) {
  const { token } = use(params);
  const router = useRouter();
  const [loading, setLoading] = useState<"accept" | "decline" | null>(null);
  const [isLoggedIn, setIsLoggedIn] = useState<boolean | null>(null);
  const inv = MOCK_INVITATION;

  useEffect(() => {
    let active = true;

    async function checkSession() {
      const authenticated = await ensureSession();
      if (active) {
        setIsLoggedIn(authenticated);
      }
    }

    checkSession();

    return () => {
      active = false;
    };
  }, []);

  const respond = async (action: "accept" | "decline") => {
    setLoading(action);
    // TODO: Call API accept/decline endpoint
    await new Promise((r) => setTimeout(r, 600));
    if (action === "accept") {
      toast("Successfully joined project");
      router.push("/projects/1");
    } else {
      toast("Invitation declined");
      router.push("/dashboard");
    }
  };

  const authQuery = `token=${encodeURIComponent(token)}&email=${encodeURIComponent(inv.email)}`;

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle>Project Invitation</CardTitle>
          <CardDescription>
            {inv.inviter} has invited you to join.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3 text-sm">
          <div className="flex justify-between">
            <span className="text-muted-foreground">Project</span>
            <span className="font-medium">{inv.projectName}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-muted-foreground">Inviter</span>
            <span>{inv.inviter}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-muted-foreground">Role</span>
            <Badge variant="secondary">{inv.role}</Badge>
          </div>
          {inv.status !== "PENDING" && (
            <p className="text-destructive">
              This invitation is no longer valid ({inv.status}).
            </p>
          )}
        </CardContent>
        <CardFooter className="flex flex-col gap-2">
          {inv.status !== "PENDING" ? (
            <Button asChild className="w-full">
              <Link href="/dashboard">Go to Dashboard</Link>
            </Button>
          ) : isLoggedIn === null ? (
            <div className="flex w-full justify-center py-2">
              <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
            </div>
          ) : isLoggedIn ? (
            <div className="flex w-full gap-2">
              <Button
                variant="outline"
                className="flex-1"
                disabled={loading !== null}
                onClick={() => respond("decline")}
              >
                Decline
              </Button>
              <Button
                className="flex-1"
                disabled={loading !== null}
                onClick={() => respond("accept")}
              >
                Accept Invitation
              </Button>
            </div>
          ) : (
            <>
              <p className="text-xs text-muted-foreground">
                Please log in or sign up first to respond to this invitation.
              </p>
              <div className="flex w-full gap-2">
                <Button asChild variant="outline" className="flex-1">
                  <Link href={`/auth?tab=login&${authQuery}`}>Login</Link>
                </Button>
                <Button asChild className="flex-1">
                  <Link href={`/auth?tab=register&${authQuery}`}>Register</Link>
                </Button>
              </div>
            </>
          )}
        </CardFooter>
      </Card>
    </div>
  );
}
