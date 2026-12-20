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
import { apiClient, ensureSession } from "@/lib/api/client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  getInvitationInfoOptions,
  acceptInvitationMutation,
  declineInvitationMutation,
  getProjectListQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";

function ActionFooter({
  isLoggedIn,
  authQuery,
  token,
}: {
  isLoggedIn: boolean;
  authQuery: string;
  token: string;
}) {
  const queryClient = useQueryClient();
  const router = useRouter();

  const acceptMutate = useMutation({
    ...acceptInvitationMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectListQueryKey({ client: apiClient }),
      });
      toast.success(data.message ?? "Invitation accepted.");
      router.replace("/dashboard");
    },
    onError: (error) => {
      toast.error(error.message ?? "Something bad happen.");
    },
  });

  const declineMutate = useMutation({
    ...declineInvitationMutation({ client: apiClient }),
    onSuccess: (data) => {
      toast.success(data.message ?? "Invitation accepted.");
      router.replace("/dashboard");
    },
    onError: (error) => {
      toast.error(error.message ?? "Something bad happen.");
    },
  });

  if (isLoggedIn) {
    null;
    return (
      <div className="flex w-full gap-2">
        <Button
          variant="outline"
          className="flex-1"
          onClick={() => declineMutate.mutate({ path: { token } })}
        >
          Decline
        </Button>
        <Button
          className="flex-1"
          onClick={() => acceptMutate.mutate({ path: { token } })}
        >
          Accept Invitation
        </Button>
      </div>
    );
  }

  return (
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
  );
}

export default function InvitationPage({
  params,
}: {
  params: Promise<{ token: string }>;
}) {
  const { token } = use(params);
  const [isLoggedIn, setIsLoggedIn] = useState<boolean | null>(null);
  const invitationInfoQuery = useQuery({
    ...getInvitationInfoOptions({ client: apiClient, path: { token } }),
  });

  const invitationInfo = invitationInfoQuery.data?.data ?? null;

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

  const authQuery = `token=${encodeURIComponent(token)}&email=${encodeURIComponent(invitationInfo?.email as string)}`;

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle>Project Invitation</CardTitle>
          <CardDescription>
            {invitationInfo?.inviterName} has invited you to join.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3 text-sm">
          {isLoggedIn === null ? (
            <div className="flex w-full justify-center py-2">
              <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
            </div>
          ) : invitationInfo ? (
            <>
              <div className="flex justify-between">
                <span className="text-muted-foreground">Project</span>
                <span className="font-medium">
                  {invitationInfo?.projectName}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-muted-foreground">Inviter</span>
                <span>{invitationInfo?.inviterName}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-muted-foreground">Role</span>
                <Badge variant="secondary" className="uppercase">
                  {invitationInfo?.role}
                </Badge>
              </div>
              {invitationInfo?.status === "Expired" && (
                <p className="text-destructive text-center">
                  This invitation is has been expired.
                </p>
              )}
            </>
          ) : (
            <p className="text-destructive text-center">
              This invitation is no longer available.
            </p>
          )}
        </CardContent>
        <CardFooter className="flex flex-col gap-2">
          {isLoggedIn === null ? (
            <div className="flex w-full justify-center py-2">
              <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
            </div>
          ) : invitationInfo?.status === "Active" ? (
            <ActionFooter
              isLoggedIn={isLoggedIn}
              authQuery={authQuery}
              token={token}
            />
          ) : (
            <Button asChild className="w-full">
              <Link href="/dashboard">Go to Dashboard</Link>
            </Button>
          )}
        </CardFooter>
      </Card>
    </div>
  );
}
