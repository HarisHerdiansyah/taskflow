"use client";

import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Loader2, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import {
  cancelProjectInvitationMutation,
  getProjectInvitationsOptions,
  getProjectInvitationsQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import AddMemberDialog from "./AddMemberDialog";

interface ProjectInvitationsProps {
  codePrefix: string;
  isArchived: boolean;
  enabled?: boolean;
}

const INVITATION_STATUS_BADGE_CONFIG: Record<
  string,
  { label: string; className: string }
> = {
  Active: {
    label: "Active",
    className:
      "bg-emerald-100 text-emerald-800 dark:bg-emerald-900 dark:text-emerald-300",
  },
  Declined: {
    label: "Declined",
    className: "bg-red-100 text-red-800 dark:bg-red-900 dark:text-red-300",
  },
  Expired: {
    label: "Expired",
    className:
      "bg-amber-100 text-amber-800 dark:bg-amber-900 dark:text-amber-300",
  },
};

export default function ProjectInvitations({
  codePrefix,
  isArchived,
  enabled = true,
}: ProjectInvitationsProps) {
  const queryClient = useQueryClient();
  const [cancellingId, setCancellingId] = useState<string | null>(null);

  const invitationsQuery = useQuery({
    ...getProjectInvitationsOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    enabled,
  });

  useEffect(() => {
    if (invitationsQuery.isError) {
      toast.error(
        getApiErrorMessage(
          invitationsQuery.error,
          "Failed to fetch project invitations.",
        ),
      );
    }
  }, [invitationsQuery.isError, invitationsQuery.error]);

  const cancelInvitationMutate = useMutation({
    ...cancelProjectInvitationMutation({ client: apiClient }),
    onMutate: (variables) => {
      setCancellingId(variables.path.invitationId);
    },
    onSuccess: async (res) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectInvitationsQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(res?.message ?? "Project invitation cancelled.");
    },
    onError: (err) => {
      toast.error(getApiErrorMessage(err, "Failed to cancel invitation."));
    },
    onSettled: () => {
      setCancellingId(null);
    },
  });

  const invitations = invitationsQuery.data?.data ?? [];

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap justify-between items-center gap-2">
          <CardTitle>Invitations</CardTitle>
          {enabled && (
            <AddMemberDialog codePrefix={codePrefix} disabled={isArchived} />
          )}
        </div>
      </CardHeader>
      <CardContent>
        <Table className="table-fixed">
          <TableHeader>
            <TableRow>
              <TableHead>Email</TableHead>
              <TableHead>Invited By</TableHead>
              <TableHead>Status</TableHead>
              <TableHead>Action</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {invitationsQuery.isPending ? (
              <TableRow>
                <TableCell colSpan={4} className="py-6 text-center">
                  <Loader2 className="mx-auto h-5 w-5 animate-spin text-muted-foreground" />
                </TableCell>
              </TableRow>
            ) : invitations.length === 0 ? (
              <TableRow>
                <TableCell
                  colSpan={4}
                  className="py-6 text-center text-muted-foreground"
                >
                  No invitations found.
                </TableCell>
              </TableRow>
            ) : (
              invitations.map((inv) => {
                const statusBadge = INVITATION_STATUS_BADGE_CONFIG[
                  inv.status
                ] ?? {
                  label: inv.status,
                  className:
                    "bg-slate-100 text-slate-800 dark:bg-slate-800 dark:text-slate-300",
                };
                const isCancelling = cancellingId === inv.id;

                return (
                  <TableRow key={inv.id}>
                    <TableCell>{inv.email}</TableCell>
                    <TableCell>{inv.invitedBy}</TableCell>
                    <TableCell>
                      <Badge
                        variant="outline"
                        className={statusBadge.className}
                      >
                        {statusBadge.label}
                      </Badge>
                    </TableCell>
                    <TableCell>
                      <Button
                        className="cursor-pointer"
                        type="button"
                        variant="ghost"
                        size="icon"
                        disabled={isArchived || isCancelling}
                        aria-label={`Cancel invitation for ${inv.email}`}
                        onClick={() =>
                          cancelInvitationMutate.mutate({
                            path: { codePrefix, invitationId: inv.id },
                          })
                        }
                      >
                        {isCancelling ? (
                          <Loader2 className="h-4 w-4 animate-spin" />
                        ) : (
                          <Trash2 className="h-4 w-4 text-destructive" />
                        )}
                      </Button>
                    </TableCell>
                  </TableRow>
                );
              })
            )}
          </TableBody>
        </Table>
      </CardContent>
    </Card>
  );
}
