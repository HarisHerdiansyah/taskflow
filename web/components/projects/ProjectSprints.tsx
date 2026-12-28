"use client";

import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { format } from "date-fns";
import { Loader2, Pencil, Plus, Trash2 } from "lucide-react";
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
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { SprintResponse } from "@/lib/api/generated";
import {
  getProjectMembersOptions,
  getProjectSprintsOptions,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { cn } from "@/lib/utils";
import DeleteSprintDialog from "./DeleteSprintDialog";
import { projectInfoQueryOptions } from "./queries";
import SprintDialog from "./SprintDialog";

const SPRINT_STATUS_META: Record<
  SprintResponse["status"],
  { label: string; className: string }
> = {
  active: {
    label: "Active",
    className:
      "bg-green-100 text-green-800 dark:bg-green-900 dark:text-green-300",
  },
  planned: {
    label: "Planned",
    className:
      "bg-blue-100 text-blue-800 dark:bg-blue-900 dark:text-blue-300",
  },
  completed: {
    label: "Completed",
    className:
      "bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
  },
};

interface ProjectSprintsProps {
  codePrefix: string;
}

export default function ProjectSprints({ codePrefix }: ProjectSprintsProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingSprint, setEditingSprint] = useState<SprintResponse | null>(
    null,
  );
  const [deletingSprint, setDeletingSprint] = useState<SprintResponse | null>(
    null,
  );

  const sprintsQuery = useQuery(
    getProjectSprintsOptions({ client: apiClient, path: { codePrefix } }),
  );
  const membersQuery = useQuery(
    getProjectMembersOptions({ client: apiClient, path: { codePrefix } }),
  );
  const infoQuery = useQuery(projectInfoQueryOptions(codePrefix));

  useEffect(() => {
    if (sprintsQuery.isError) {
      toast.error(
        getApiErrorMessage(sprintsQuery.error, "Failed to load sprints."),
      );
    }
  }, [sprintsQuery.isError, sprintsQuery.error]);

  const sprints = sprintsQuery.data?.data ?? [];
  const members = membersQuery.data?.data ?? [];
  const projectStatus = infoQuery.data?.data?.status ?? null;

  const currentUser = getCurrentUser();
  const me = members.find((m) => m.userId === currentUser?.userId);
  const isPrivileged = me?.role === "admin" || me?.role === "maintainer";
  const isArchived = projectStatus === "archived";
  const canManage = isPrivileged && !isArchived;
  const hasActiveSprint = sprints.some((s) => s.status === "active");
  const now = new Date();

  function openCreateDialog() {
    setEditingSprint(null);
    setDialogOpen(true);
  }

  function openEditDialog(sprint: SprintResponse) {
    setEditingSprint(sprint);
    setDialogOpen(true);
  }

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <CardTitle>Sprints</CardTitle>
            <CardDescription>
              Organize project delivery into time-boxed sprints. Only one sprint
              can be active at a time.
            </CardDescription>
          </div>
          {canManage && (
            <Button onClick={openCreateDialog}>
              <Plus />
              Add Sprint
            </Button>
          )}
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        {!sprintsQuery.isPending && isArchived && (
          <p className="text-sm text-muted-foreground">
            This project is archived. Sprints are read-only.
          </p>
        )}
        {!sprintsQuery.isPending && !isArchived && !isPrivileged && (
          <p className="text-sm text-muted-foreground">
            Only project admins and maintainers can manage sprints.
          </p>
        )}

        {sprintsQuery.isPending ? (
          <div className="flex justify-center py-8">
            <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
          </div>
        ) : sprints.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            No sprints yet. Create a sprint to segment work on your board.
          </p>
        ) : (
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Title</TableHead>
                  <TableHead className="w-[150px]">Status</TableHead>
                  <TableHead className="w-[140px]">Start Date</TableHead>
                  <TableHead className="w-[140px]">End Date</TableHead>
                  {canManage && (
                    <TableHead className="w-[110px] text-right">
                      Actions
                    </TableHead>
                  )}
                </TableRow>
              </TableHeader>
              <TableBody>
                {sprints.map((sprint) => {
                  const statusMeta = SPRINT_STATUS_META[sprint.status];
                  const endDate = new Date(sprint.endDate);
                  const isOverdue = sprint.status === "active" && endDate < now;

                  return (
                    <TableRow key={sprint.id}>
                      <TableCell>
                        <div className="max-w-[360px]">
                          <p className="font-medium truncate">{sprint.title}</p>
                          {sprint.description && (
                            <p className="text-xs text-muted-foreground truncate">
                              {sprint.description}
                            </p>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-1.5">
                          <Badge
                            variant="outline"
                            className={statusMeta.className}
                          >
                            {statusMeta.label}
                          </Badge>
                          {isOverdue && (
                            <Badge variant="destructive" className="text-[11px]">
                              Overdue
                            </Badge>
                          )}
                        </div>
                      </TableCell>
                      <TableCell className="text-sm">
                        {format(new Date(sprint.startDate), "dd MMM yyyy")}
                      </TableCell>
                      <TableCell
                        className={cn(
                          "text-sm",
                          isOverdue && "text-destructive font-medium",
                        )}
                      >
                        {format(endDate, "dd MMM yyyy")}
                      </TableCell>
                      {canManage && (
                        <TableCell className="text-right">
                          <div className="flex justify-end items-center gap-1.5">
                            <Button
                              type="button"
                              variant="outline"
                              size="icon"
                              aria-label={`Edit ${sprint.title}`}
                              onClick={() => openEditDialog(sprint)}
                            >
                              <Pencil className="h-4 w-4" />
                            </Button>
                            <Button
                              type="button"
                              variant="outline"
                              size="icon"
                              aria-label={`Delete ${sprint.title}`}
                              onClick={() => setDeletingSprint(sprint)}
                            >
                              <Trash2 className="h-4 w-4 text-destructive" />
                            </Button>
                          </div>
                        </TableCell>
                      )}
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </div>
        )}

        <SprintDialog
          codePrefix={codePrefix}
          open={dialogOpen}
          onOpenChange={setDialogOpen}
          sprint={editingSprint}
          hasActiveSprint={hasActiveSprint}
        />

        <DeleteSprintDialog
          codePrefix={codePrefix}
          sprint={deletingSprint}
          open={deletingSprint !== null}
          onOpenChange={(open) => {
            if (!open) setDeletingSprint(null);
          }}
        />
      </CardContent>
    </Card>
  );
}
