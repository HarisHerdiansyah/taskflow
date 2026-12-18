"use client";

import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { formatDistanceToNow } from "date-fns";
import { Laptop, Loader2, Smartphone } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { apiClient, clearAccessToken } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import {
  getActiveSessionsOptions,
  getActiveSessionsQueryKey,
  revokeAllSessionsMutation,
  revokeSessionMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

export default function ActiveSessions() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [revokingId, setRevokingId] = useState<string | null>(null);

  const { data, isPending, isError, error } = useQuery(
    getActiveSessionsOptions({ client: apiClient }),
  );

  useEffect(() => {
    if (isError) {
      toast.error(
        getApiErrorMessage(error, "Failed to load active sessions."),
      );
    }
  }, [isError, error]);

  const revokeMutate = useMutation({
    ...revokeSessionMutation({ client: apiClient }),
    onMutate: (variables) => {
      setRevokingId(variables.path.sessionId);
    },
    onSuccess: async (resData) => {
      await queryClient.invalidateQueries({
        queryKey: getActiveSessionsQueryKey({ client: apiClient }),
      });
      toast.success(resData?.message ?? "Session revoked.");
    },
    onError: (err) => {
      toast.error(getApiErrorMessage(err, "Failed to revoke session."));
    },
    onSettled: () => {
      setRevokingId(null);
    },
  });

  const revokeAllMutate = useMutation({
    ...revokeAllSessionsMutation({ client: apiClient }),
    onSuccess: (resData) => {
      toast.success(resData?.message ?? "All sessions revoked.");
      clearAccessToken();
      queryClient.clear();
      router.replace("/auth");
    },
    onError: (err) => {
      toast.error(getApiErrorMessage(err, "Failed to revoke all sessions."));
    },
  });

  if (isPending) {
    return (
      <div className="flex justify-center py-6">
        <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
      </div>
    );
  }

  const sessions = data?.data ?? [];

  if (sessions.length === 0) {
    return (
      <p className="text-sm text-muted-foreground">No active sessions found.</p>
    );
  }

  return (
    <div className="space-y-4">
      <ul className="space-y-3">
        {sessions.map((s) => (
          <li
            key={s.sessionId}
            className="flex items-center justify-between rounded-md border p-3"
          >
            <div className="flex items-center gap-3">
              {s.mobile ? (
                <Smartphone className="h-5 w-5" />
              ) : (
                <Laptop className="h-5 w-5" />
              )}
              <div className="text-sm">
                <p className="font-medium">
                  {s.device}{" "}
                  {s.current && <Badge variant="secondary">This device</Badge>}
                </p>
                <p className="text-muted-foreground">
                  {s.ipAddress} ·{" "}
                  {formatDistanceToNow(new Date(s.lastActive), {
                    addSuffix: true,
                  })}
                </p>
              </div>
            </div>
            {!s.current && (
              <Button
                variant="outline"
                size="sm"
                disabled={
                  revokingId === s.sessionId || revokeAllMutate.isPending
                }
                onClick={() =>
                  revokeMutate.mutate({ path: { sessionId: s.sessionId } })
                }
              >
                {revokingId === s.sessionId ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  "Revoke"
                )}
              </Button>
            )}
          </li>
        ))}
      </ul>

      <div className="flex justify-end">
        <Button
          variant="destructive"
          size="sm"
          disabled={revokeAllMutate.isPending}
          onClick={() => revokeAllMutate.mutate({})}
        >
          {revokeAllMutate.isPending ? (
            <>
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              Revoking...
            </>
          ) : (
            "Revoke All Sessions"
          )}
        </Button>
      </div>
    </div>
  );
}
