"use client";

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Card, CardContent } from "@/components/ui/card";
import { LoadingOverlay } from "@/components/ui/loading-overlay";
import { Switch } from "@/components/ui/switch";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage, isApiConflictError } from "@/lib/api/errors";
import type {
  TicketInfoResponse,
  UpdateTicketRequest,
} from "@/lib/api/generated";
import {
  getMyActiveTicketsQueryKey,
  getProjectListQueryKey,
  getProjectMembersOptions,
  getProjectSprintsOptions,
  getProjectTicketListQueryKey,
  getProjectTicketsQueryKey,
  getTicketDetailQueryKey,
  getTicketStatusesOptions,
  updateTicketMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import {
  DEFAULT_STATUS_COLOR,
  PRIORITY_META,
  PRIORITY_OPTIONS,
} from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";
import {
  MemberBadge,
  SidebarDatePickerField,
  SidebarDropdownField,
  SidebarField,
  type TicketMember,
} from "./TicketSidebarFields";
import { Separator } from "@/components/ui/separator";
import { toast } from "sonner";
import { endOfDay, isSameDay } from "date-fns";

interface StatusOption {
  id: string;
  name: string;
  colorHex: string;
}

interface SprintOption {
  id: string;
  title: string;
  status?: "planned" | "active" | "completed";
}

interface TicketSidebarProps {
  ticket: TicketInfoResponse;
  readOnly?: boolean;
}

function parseOptionalDate(raw?: string): Date | undefined {
  if (!raw) return undefined;
  const parsed = new Date(raw);
  return Number.isNaN(parsed.getTime()) ? undefined : parsed;
}

export default function TicketSidebar({
  ticket,
  readOnly = false,
}: TicketSidebarProps) {
  const codePrefix = ticket.projectCodePrefix;

  const { data: statusesRes } = useQuery({
    ...getTicketStatusesOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    staleTime: 5 * 60 * 1000,
  });

  const { data: membersRes } = useQuery({
    ...getProjectMembersOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    staleTime: 5 * 60 * 1000,
  });

  const { data: sprintsRes } = useQuery({
    ...getProjectSprintsOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    staleTime: 5 * 60 * 1000,
  });

  const assigneeId = ticket.assigneeId ?? null;
  const dueDate = parseOptionalDate(ticket.dueDate);

  const statusOptions: StatusOption[] = statusesRes?.data?.map((s) => ({
    id: s.id,
    name: s.name,
    colorHex: s.colorHex,
  })) ?? [
    {
      id: ticket.statusId,
      name: ticket.status,
      colorHex: DEFAULT_STATUS_COLOR,
    },
  ];

  const selectedStatus: StatusOption = statusOptions.find(
    (s) => s.id === ticket.statusId,
  ) ?? {
    id: ticket.statusId,
    name: ticket.status,
    colorHex: DEFAULT_STATUS_COLOR,
  };

  const memberOptions: TicketMember[] =
    membersRes?.data?.map((m) => ({
      userId: m.userId,
      userName: m.userName,
    })) ?? [];

  const selectedAssignee: TicketMember | null =
    memberOptions.find((m) => m.userId === assigneeId) ??
    (assigneeId && ticket.assignee
      ? { userId: assigneeId, userName: ticket.assignee }
      : null);

  const reporter: TicketMember | null =
    ticket.reporterId && ticket.reporter
      ? { userId: ticket.reporterId, userName: ticket.reporter }
      : null;

  const allSprints = sprintsRes?.data ?? [];
  const sprintOptions: Array<SprintOption | null> = [
    null,
    ...allSprints
      .filter((s) => s.status === "active" || s.status === "planned")
      .map((s) => ({
        id: s.id,
        title: s.title,
        status: s.status,
      })),
  ];

  const selectedSprint: SprintOption | null = ticket.sprintId
    ? (allSprints.find((s) => s.id === ticket.sprintId) ??
      (ticket.sprintTitle
        ? { id: ticket.sprintId, title: ticket.sprintTitle }
        : null))
    : null;

  const currentUser = getCurrentUser();
  const currentMember = membersRes?.data?.find(
    (m) => m.userId === currentUser?.userId,
  );
  const canManageVisibility =
    currentMember?.role === "admin" || currentMember?.role === "maintainer";

  const queryClient = useQueryClient();
  const updateTicketMutate = useMutation({
    ...updateTicketMutation({ client: apiClient }),
    onSuccess: async (res) => {
      const detailKey = getTicketDetailQueryKey({
        client: apiClient,
        path: { ticketCode: ticket.code },
      });
      if (res?.data) {
        queryClient.setQueryData(detailKey, res);
      } else {
        await queryClient.invalidateQueries({ queryKey: detailKey });
      }
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: getProjectTicketsQueryKey({
            client: apiClient,
            path: { codePrefix },
          }),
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
        queryClient.invalidateQueries({
          queryKey: getProjectListQueryKey({ client: apiClient }),
        }),
      ]);
      toast.success(res.message ?? "Ticket updated.");
    },
    onError: async (error) => {
      toast.error(getApiErrorMessage(error, "Failed to update ticket."));
      if (isApiConflictError(error)) {
        await Promise.all([
          queryClient.invalidateQueries({
            queryKey: getTicketDetailQueryKey({
              client: apiClient,
              path: { ticketCode: ticket.code },
            }),
          }),
          queryClient.invalidateQueries({
            queryKey: getProjectTicketsQueryKey({
              client: apiClient,
              path: { codePrefix },
            }),
          }),
          queryClient.invalidateQueries({
            queryKey: getProjectTicketListQueryKey({
              client: apiClient,
              path: { codePrefix },
            }),
          }),
        ]);
      }
    },
  });

  const controlsDisabled = readOnly || updateTicketMutate.isPending;

  function onUpdate(body: UpdateTicketRequest) {
    if (readOnly || updateTicketMutate.isPending) return;
    updateTicketMutate.mutate({
      path: { ticketCode: ticket.code },
      body,
    });
  }

  return (
    <Card className="self-start sticky top-6 overflow-hidden">
      <LoadingOverlay show={updateTicketMutate.isPending} />
      <CardContent>
        <div className="space-y-2">
          <SidebarDropdownField
            label="Status"
            value={selectedStatus}
            options={statusOptions}
            getOptionKey={(option) => option.id}
            disabled={controlsDisabled}
            onSelect={(option) => {
              if (option.id === ticket.statusId) return;
              onUpdate({
                statusId: option.id,
                version: ticket.version,
              });
            }}
            renderItem={(option) => (
              <>
                <span
                  className="inline-block h-2 w-2 rounded-full"
                  style={{ backgroundColor: option.colorHex }}
                />
                <span className="text-sm">{option.name}</span>
              </>
            )}
          />

          <SidebarDropdownField
            label="Sprint"
            value={selectedSprint}
            options={sprintOptions}
            getOptionKey={(option) => option?.id ?? "backlog"}
            disabled={controlsDisabled}
            onSelect={(option) => {
              if (!option) {
                if (!ticket.sprintId) return;
                onUpdate({
                  clearSprint: true,
                  version: ticket.version,
                });
                return;
              }
              if (option.id === ticket.sprintId) return;
              onUpdate({
                sprintId: option.id,
                version: ticket.version,
              });
            }}
            renderItem={(option) =>
              option ? (
                <span className="flex items-center gap-1.5 truncate">
                  <span className="text-sm truncate">{option.title}</span>
                  {option.status && (
                    <span className="text-xs capitalize text-muted-foreground">
                      ({option.status})
                    </span>
                  )}
                </span>
              ) : (
                <span className="text-sm text-muted-foreground">Backlog</span>
              )
            }
          />

          <SidebarDropdownField
            label="Priority"
            value={ticket.priority}
            options={PRIORITY_OPTIONS}
            getOptionKey={(option) => option}
            disabled={controlsDisabled}
            onSelect={(option) => {
              if (option === ticket.priority) return;
              onUpdate({ priority: option, version: ticket.version });
            }}
            renderItem={(option) => {
              const {
                label,
                icon: PriorityIcon,
                colorClass,
              } = PRIORITY_META[option];
              return (
                <>
                  <PriorityIcon className={cn("h-4 w-4", colorClass)} />
                  <span className="text-sm">{label}</span>
                </>
              );
            }}
          />

          <SidebarDatePickerField
            label="Due Date"
            value={dueDate}
            placeholder="Set due date"
            disabled={controlsDisabled}
            onSelect={(value) => {
              if (!value) return;
              if (dueDate && isSameDay(value, dueDate)) return;
              onUpdate({
                dueDate: endOfDay(value).toISOString(),
                version: ticket.version,
              });
            }}
          />

          <SidebarDropdownField
            label="Assignee"
            value={selectedAssignee}
            options={memberOptions}
            getOptionKey={(member) => member?.userId ?? "unassigned"}
            disabled={controlsDisabled}
            onSelect={(member) => {
              if (assigneeId === member?.userId) return;
              onUpdate({
                assigneeId: member?.userId,
                version: ticket.version,
              });
            }}
            renderItem={(member) => <MemberBadge member={member} />}
          />

          <Separator />

          <SidebarField label="Reporter">
            <MemberBadge member={reporter} emptyLabel="Unknown" />
          </SidebarField>

          {canManageVisibility && (
            <>
              <Separator />
              <div className="space-y-1">
                <SidebarField label="Visible to Members">
                  <Switch
                    checked={ticket.isVisibleToMember}
                    disabled={controlsDisabled}
                    onCheckedChange={(checked) => {
                      if (checked === ticket.isVisibleToMember) return;
                      onUpdate({
                        isVisibleToMember: checked,
                        version: ticket.version,
                      });
                    }}
                  />
                </SidebarField>
                {!ticket.isVisibleToMember && (
                  <p className="text-xs text-muted-foreground">
                    Hidden from regular project members.
                  </p>
                )}
              </div>
            </>
          )}
        </div>
      </CardContent>
    </Card>
  );
}
