"use client";

import { useState } from "react";
import Link from "next/link";
import { format } from "date-fns";
import { toast } from "sonner";
import {
  DndContext,
  DragOverlay,
  type DragEndEvent,
  type DragStartEvent,
  PointerSensor,
  useSensor,
  useSensors,
} from "@dnd-kit/core";
import {
  Archive,
  ArrowDownWideNarrow,
  ArrowUpNarrowWide,
  CalendarClock,
  Loader2,
  Settings,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import type {
  BoardStatusResponse,
  ProjectTicketResponse,
} from "@/lib/api/generated";
import { getApiErrorMessage, isApiConflictError } from "@/lib/api/errors";
import {
  sortTicketsByPriority,
  type PrioritySortDirection,
} from "@/lib/ticket-priority";
import { projectInfoQueryOptions } from "./queries";
import TicketCard from "./TicketCard";
import TicketContainer from "./TicketContainer";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiClient } from "@/lib/api/client";
import {
  getMyActiveTicketsQueryKey,
  getProjectTicketListQueryKey,
  getProjectTicketsOptions,
  getProjectTicketsQueryKey,
  getTicketDetailQueryKey,
  updateTicketMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface KanbanBoardProps {
  codePrefix: string;
}

export default function KanbanBoard({ codePrefix }: KanbanBoardProps) {
  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: { distance: 5 },
    }),
  );

  const queryClient = useQueryClient();
  const [prioritySort, setPrioritySort] =
    useState<PrioritySortDirection>("desc");
  const [activeTicket, setActiveTicket] =
    useState<ProjectTicketResponse | null>(null);

  const { data: projectInfoRes } = useQuery(
    projectInfoQueryOptions(codePrefix),
  );
  const isArchived = projectInfoRes?.data?.status === "archived";

  const { data, isPending, isError, error } = useQuery({
    ...getProjectTicketsOptions({ path: { codePrefix }, client: apiClient }),
  });

  const boardKey = getProjectTicketsQueryKey({
    client: apiClient,
    path: { codePrefix },
  });

  const workflows = data?.data?.workflows ?? ([] as BoardStatusResponse[]);
  const ticketsByStatus =
    data?.data?.tickets ?? ({} as Record<string, ProjectTicketResponse[]>);
  const activeSprint = data?.data?.activeSprint ?? null;

  const updateTicketMutate = useMutation({
    ...updateTicketMutation({ client: apiClient }),
    onMutate: async (variables) => {
      await queryClient.cancelQueries({ queryKey: boardKey });

      const previousData = queryClient.getQueryData<typeof data>(boardKey);
      if (!previousData?.data) {
        return;
      }

      const actualData = previousData.data;
      const targetWorkflow = workflows.find(
        (w) => w.id === variables.body.statusId,
      );
      if (!targetWorkflow) return;

      const allTickets = Object.values(actualData.tickets).flat();
      const ticket = allTickets.find(
        (t) => t.code === variables.path.ticketCode,
      );
      if (!ticket) return;

      const copiedData = {
        ...actualData,
        tickets: {
          ...actualData.tickets,
          [ticket.status]: (actualData.tickets[ticket.status] ?? []).filter(
            (t) => t.code !== variables.path.ticketCode,
          ),
          [targetWorkflow.status]: actualData.tickets[targetWorkflow.status]
            ? [...actualData.tickets[targetWorkflow.status]]
            : [],
        },
      };

      copiedData.tickets[targetWorkflow.status].push({
        ...ticket,
        status: targetWorkflow.status,
      });

      queryClient.setQueryData(boardKey, {
        ...previousData,
        data: copiedData,
      });

      return { previousData };
    },
    onSuccess: async (res, variable) => {
      const detailKey = getTicketDetailQueryKey({
        client: apiClient,
        path: { ticketCode: variable.path.ticketCode },
      });
      if (res?.data) {
        const updatedTicket = res.data;
        queryClient.setQueryData(detailKey, res);
        queryClient.setQueryData<typeof data>(boardKey, (current) => {
          if (!current?.data) return current;
          const nextTickets: Record<string, ProjectTicketResponse[]> = {};
          let found: ProjectTicketResponse | undefined;
          for (const [statusName, list] of Object.entries(
            current.data.tickets,
          )) {
            nextTickets[statusName] = list.filter((t) => {
              if (t.code === variable.path.ticketCode) {
                found = {
                  ...t,
                  status: updatedTicket.status,
                  version: updatedTicket.version,
                };
                return false;
              }
              return true;
            });
          }
          if (!found) return current;
          nextTickets[updatedTicket.status] = [
            ...(nextTickets[updatedTicket.status] ?? []),
            found,
          ];
          return {
            ...current,
            data: { ...current.data, tickets: nextTickets },
          };
        });
      } else {
        await queryClient.invalidateQueries({ queryKey: detailKey });
      }
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: boardKey,
        }),
        queryClient.invalidateQueries({
          queryKey: getProjectTicketListQueryKey({
            client: apiClient,
            path: { codePrefix },
          }),
        }),
        queryClient.invalidateQueries({
          queryKey: getMyActiveTicketsQueryKey({ client: apiClient }),
        }),
      ]);
      toast.success(res.message ?? "Status updated.");
    },
    onError: async (error, _, context) => {
      if (context?.previousData) {
        queryClient.setQueryData(boardKey, context.previousData);
      }
      toast.error(
        getApiErrorMessage(error, "Failed to update ticket status."),
      );
      if (isApiConflictError(error)) {
        await queryClient.invalidateQueries({ queryKey: boardKey });
      }
    },
  });

  const pendingTicketCode = updateTicketMutate.isPending
    ? updateTicketMutate.variables?.path.ticketCode
    : undefined;

  const handleDragStart = (event: DragStartEvent) => {
    if (isArchived) return;
    const ticket = event.active.data.current?.ticket as
      | ProjectTicketResponse
      | undefined;
    setActiveTicket(ticket ?? null);
  };

  const handleDragCancel = () => {
    setActiveTicket(null);
  };

  const handleDragEnd = (event: DragEndEvent) => {
    setActiveTicket(null);
    const { active, over } = event;
    if (isArchived || !over) return;

    const ticket = active.data.current?.ticket as
      | ProjectTicketResponse
      | undefined;
    const targetWorkflow = workflows.find((w) => w.id === String(over.id));
    if (
      !ticket ||
      !targetWorkflow ||
      ticket.status === targetWorkflow.status ||
      pendingTicketCode === ticket.code
    ) {
      return;
    }

    updateTicketMutate.mutate({
      path: { ticketCode: ticket.code },
      body: { statusId: targetWorkflow.id, version: ticket.version },
    });
  };

  if (isPending) {
    return (
      <div className="px-4 md:px-6 lg:px-12 py-10 flex justify-center">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  if (isError) {
    return (
      <div className="px-4 md:px-6 lg:px-12 py-4">
        <Card>
          <CardContent className="py-8 text-center text-sm text-destructive">
            {getApiErrorMessage(error, "Failed to load project board.")}
          </CardContent>
        </Card>
      </div>
    );
  }

  if (!activeSprint) {
    return (
      <div className="px-4 md:px-6 lg:px-12 pb-10 space-y-3">
        {isArchived && (
          <div className="flex items-center gap-2 rounded-md border border-slate-300 bg-slate-100 px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300 w-fit">
            <Archive className="h-3.5 w-3.5 shrink-0" />
            <span>
              This project is archived and currently in read-only mode.
            </span>
          </div>
        )}
        <Card>
          <CardContent className="py-12 flex flex-col items-center text-center gap-3">
            <CalendarClock className="h-9 w-9 text-muted-foreground" />
            <div className="space-y-1 max-w-md">
              <h2 className="text-base font-semibold">No active sprint</h2>
              <p className="text-sm text-muted-foreground">
                The Kanban board displays tickets assigned to the active sprint.
                Create or activate a sprint in Project Settings, or switch to
                the All Tickets tab to view backlog items.
              </p>
            </div>
            <Button variant="outline" size="sm" asChild>
              <Link href={`/projects/${codePrefix}/detail`}>
                <Settings className="h-4 w-4" />
                Manage Sprints
              </Link>
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  const isSprintOverdue = new Date(activeSprint.endDate) < new Date();

  return (
    <>
      <div className="px-4 md:px-6 lg:px-12 pb-2 flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <div className="flex flex-wrap items-center gap-2 rounded-md border bg-muted/40 px-2.5 py-1 text-xs">
            <Badge
              variant="secondary"
              className="bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-transparent text-[11px]"
            >
              Active Sprint
            </Badge>
            <span className="font-medium text-foreground">
              {activeSprint.title}
            </span>
            <span className="text-muted-foreground">
              {format(new Date(activeSprint.startDate), "dd MMM")} –{" "}
              {format(new Date(activeSprint.endDate), "dd MMM yyyy")}
            </span>
            {isSprintOverdue && (
              <Badge variant="destructive" className="text-[10px]">
                Overdue
              </Badge>
            )}
          </div>
          {isArchived && (
            <div className="flex items-center gap-2 rounded-md border border-slate-300 bg-slate-100 px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300">
              <Archive className="h-3.5 w-3.5 shrink-0" />
              <span>
                This project is archived and currently in read-only mode.
              </span>
            </div>
          )}
        </div>
        <Button
          type="button"
          variant="outline"
          size="sm"
          className="ml-auto h-8 text-xs"
          onClick={() =>
            setPrioritySort((prev) => (prev === "desc" ? "asc" : "desc"))
          }
        >
          {prioritySort === "desc" ? (
            <>
              <ArrowDownWideNarrow className="h-4 w-4" />
              Priority: Critical → Low
            </>
          ) : (
            <>
              <ArrowUpNarrowWide className="h-4 w-4" />
              Priority: Low → Critical
            </>
          )}
        </Button>
      </div>

      <DndContext
        sensors={sensors}
        onDragStart={handleDragStart}
        onDragCancel={handleDragCancel}
        onDragEnd={handleDragEnd}
      >
        <div className="overflow-x-auto px-4 md:px-6 lg:px-12 pt-2 pb-10">
          <div className="flex w-max min-w-full gap-4">
            {workflows.map((workflow) => (
              <TicketContainer
                key={workflow.id}
                workflow={workflow}
                tickets={sortTicketsByPriority(
                  ticketsByStatus[workflow.status] ?? [],
                  prioritySort,
                )}
                disabled={isArchived}
                pendingTicketCode={pendingTicketCode}
              />
            ))}
          </div>
        </div>
        <DragOverlay>
          {activeTicket ? <TicketCard ticket={activeTicket} isOverlay /> : null}
        </DragOverlay>
      </DndContext>
    </>
  );
}
