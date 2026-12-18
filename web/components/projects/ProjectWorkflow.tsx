"use client";

import { useCallback, useEffect, useState } from "react";
import { ArrowDown, ArrowUp, Loader2, Pencil, Plus, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import {
  getProjectInfo,
  getProjectMembers,
  getTicketStatuses,
  reorderTicketStatuses,
  type ApiResponseVoid,
  type ProjectInfoResponse,
  type ProjectMemberResponse,
  type TicketStatusResponse,
} from "@/lib/api/generated";
import DeleteStatusDialog from "./DeleteStatusDialog";
import WorkflowStatusDialog from "./WorkflowStatusDialog";

interface ProjectWorkflowProps {
  codePrefix: string;
}

export default function ProjectWorkflow({ codePrefix }: ProjectWorkflowProps) {
  const [statuses, setStatuses] = useState<TicketStatusResponse[]>([]);
  const [members, setMembers] = useState<ProjectMemberResponse[]>([]);
  const [projectStatus, setProjectStatus] = useState<
    ProjectInfoResponse["status"] | null
  >(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isReordering, setIsReordering] = useState(false);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingStatus, setEditingStatus] =
    useState<TicketStatusResponse | null>(null);
  const [deletingStatus, setDeletingStatus] =
    useState<TicketStatusResponse | null>(null);

  const currentUser = getCurrentUser();
  const me = members.find((m) => m.email === currentUser?.email);
  const isAdmin = me?.role === "admin";
  const isArchived = projectStatus === "archived";
  const canManage = isAdmin && !isArchived;

  const fetchWorkflowData = useCallback(async () => {
    try {
      const [statusRes, memberRes, infoRes] = await Promise.all([
        getTicketStatuses({ client: apiClient, path: { codePrefix } }),
        getProjectMembers({ client: apiClient, path: { codePrefix } }),
        getProjectInfo({ client: apiClient, path: { codePrefix } }),
      ]);

      if (statusRes.error) {
        const apiError = statusRes.error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to load workflow stages.");
      } else {
        setStatuses(statusRes.data?.data ?? []);
      }

      if (!memberRes.error && memberRes.data?.data) {
        setMembers(memberRes.data.data);
      }

      if (!infoRes.error && infoRes.data?.data) {
        setProjectStatus(infoRes.data.data.status);
      }
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsLoading(false);
    }
  }, [codePrefix]);

  useEffect(() => {
    void fetchWorkflowData();
  }, [fetchWorkflowData]);

  async function handleMove(index: number, direction: -1 | 1) {
    const targetIndex = index + direction;
    if (targetIndex < 0 || targetIndex >= statuses.length || isReordering) {
      return;
    }

    const nextStatuses = [...statuses];
    const [moved] = nextStatuses.splice(index, 1);
    nextStatuses.splice(targetIndex, 0, moved);

    setIsReordering(true);
    try {
      const { data, error } = await reorderTicketStatuses({
        client: apiClient,
        path: { codePrefix },
        body: { statusIds: nextStatuses.map((s) => s.id) },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to reorder workflow stages.");
        return;
      }

      if (data?.data) {
        setStatuses(data.data);
      }
      toast.success(data?.message ?? "Workflow order updated.");
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsReordering(false);
    }
  }

  function openCreateDialog() {
    setEditingStatus(null);
    setDialogOpen(true);
  }

  function openEditDialog(status: TicketStatusResponse) {
    setEditingStatus(status);
    setDialogOpen(true);
  }

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <CardTitle>Workflow Stages</CardTitle>
            <CardDescription>
              Configure board column names, hex colors, display order, and
              completion stages.
            </CardDescription>
          </div>
          {canManage && (
            <Button onClick={openCreateDialog}>
              <Plus />
              Add Stage
            </Button>
          )}
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        {!isLoading && isArchived && (
          <p className="text-sm text-muted-foreground">
            This project is archived. Workflow stages are read-only.
          </p>
        )}
        {!isLoading && !isArchived && !isAdmin && (
          <p className="text-sm text-muted-foreground">
            Only project admins can manage workflow stages.
          </p>
        )}

        {isLoading ? (
          <div className="flex justify-center py-8">
            <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
          </div>
        ) : statuses.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            No workflow stages found.
          </p>
        ) : (
          <ul className="space-y-3">
            {statuses.map((status, index) => (
              <li
                key={status.id}
                className="flex flex-wrap items-center justify-between gap-3 rounded-md border p-3"
              >
                <div className="flex flex-wrap items-center gap-3">
                  {canManage && (
                    <div className="flex items-center gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        aria-label={`Move ${status.name} up`}
                        disabled={index === 0 || isReordering}
                        onClick={() => void handleMove(index, -1)}
                      >
                        <ArrowUp className="h-4 w-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        aria-label={`Move ${status.name} down`}
                        disabled={index === statuses.length - 1 || isReordering}
                        onClick={() => void handleMove(index, 1)}
                      >
                        <ArrowDown className="h-4 w-4" />
                      </Button>
                    </div>
                  )}

                  <span
                    className="inline-flex items-center rounded px-2.5 py-1 text-xs font-semibold text-white"
                    style={{ backgroundColor: status.colorHex }}
                  >
                    {status.name}
                  </span>

                  <Badge variant="outline" className="font-mono text-xs">
                    {status.colorHex}
                  </Badge>

                  {status.isDone && <Badge variant="secondary">Done</Badge>}
                </div>

                <div className="flex items-center gap-2">
                  <span className="text-sm text-muted-foreground mr-2">
                    {status.ticketCount ?? 0} ticket(s)
                  </span>

                  {canManage && (
                    <>
                      <Button
                        type="button"
                        variant="outline"
                        size="icon"
                        aria-label={`Edit ${status.name}`}
                        onClick={() => openEditDialog(status)}
                      >
                        <Pencil className="h-4 w-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="icon"
                        aria-label={`Delete ${status.name}`}
                        disabled={statuses.length <= 1}
                        onClick={() => setDeletingStatus(status)}
                      >
                        <Trash2 className="h-4 w-4 text-destructive" />
                      </Button>
                    </>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}

        <WorkflowStatusDialog
          codePrefix={codePrefix}
          open={dialogOpen}
          onOpenChange={setDialogOpen}
          status={editingStatus}
          onSaved={fetchWorkflowData}
        />

        <DeleteStatusDialog
          codePrefix={codePrefix}
          status={deletingStatus}
          otherStatuses={statuses.filter((s) => s.id !== deletingStatus?.id)}
          open={deletingStatus !== null}
          onOpenChange={(open) => {
            if (!open) setDeletingStatus(null);
          }}
          onDeleted={fetchWorkflowData}
        />
      </CardContent>
    </Card>
  );
}
