"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { formatDistanceToNow } from "date-fns";
import { Laptop, Loader2, Smartphone } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { apiClient, clearAccessToken } from "@/lib/api/client";
import {
  getActiveSessions,
  revokeAllSessions,
  revokeSession,
  type ActiveSessionResponse,
  type ApiResponseVoid,
} from "@/lib/api/generated";

export default function ActiveSessions() {
  const router = useRouter();
  const [sessions, setSessions] = useState<ActiveSessionResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [revokingId, setRevokingId] = useState<string | null>(null);
  const [isRevokingAll, setIsRevokingAll] = useState(false);

  useEffect(() => {
    let active = true;

    async function fetchSessions() {
      try {
        const { data, error } = await getActiveSessions({ client: apiClient });
        if (!active) return;

        if (error) {
          const apiError = error as Partial<ApiResponseVoid> | undefined;
          toast.error(apiError?.message ?? "Failed to load active sessions.");
          return;
        }

        setSessions(data?.data ?? []);
      } catch {
        if (active) {
          toast.error("Unable to reach the server. Please try again.");
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    void fetchSessions();

    return () => {
      active = false;
    };
  }, []);

  async function handleRevoke(sessionId: string) {
    setRevokingId(sessionId);

    try {
      const { data, error } = await revokeSession({
        client: apiClient,
        path: { sessionId },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to revoke session.");
        return;
      }

      setSessions((prev) => prev.filter((s) => s.sessionId !== sessionId));
      toast.success(data?.message ?? "Session revoked.");
    } catch {
      toast.error("Unable to reach the server. Please try again.");
    } finally {
      setRevokingId(null);
    }
  }

  async function handleRevokeAll() {
    setIsRevokingAll(true);

    try {
      const { data, error } = await revokeAllSessions({ client: apiClient });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to revoke all sessions.");
        return;
      }

      toast.success(data?.message ?? "All sessions revoked.");
      clearAccessToken();
      router.replace("/auth");
    } catch {
      toast.error("Unable to reach the server. Please try again.");
    } finally {
      setIsRevokingAll(false);
    }
  }

  if (isLoading) {
    return (
      <div className="flex justify-center py-6">
        <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
      </div>
    );
  }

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
                disabled={revokingId === s.sessionId || isRevokingAll}
                onClick={() => void handleRevoke(s.sessionId)}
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
          disabled={isRevokingAll}
          onClick={() => void handleRevokeAll()}
        >
          {isRevokingAll ? (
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
