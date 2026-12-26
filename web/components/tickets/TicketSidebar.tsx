"use client";

import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Card, CardContent } from "@/components/ui/card";
import { apiClient } from "@/lib/api/client";
import type { TicketInfoResponse } from "@/lib/api/generated";
import {
  getProjectMembersOptions,
  getTicketStatusesOptions,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import {
  DEFAULT_STATUS_COLOR,
  PRIORITY_META,
  PRIORITY_OPTIONS,
  type TicketPriority,
} from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";
import {
  MemberBadge,
  SidebarDatePickerField,
  SidebarDropdownField,
  SidebarField,
  type TicketMember,
} from "./TicketSidebarFields";

interface StatusOption {
  id: string;
  name: string;
  colorHex: string;
}

interface TicketSidebarProps {
  ticket: TicketInfoResponse;
}

function parseOptionalDate(raw?: string): Date | undefined {
  if (!raw) return undefined;
  const parsed = new Date(raw);
  return Number.isNaN(parsed.getTime()) ? undefined : parsed;
}

export default function TicketSidebar({ ticket }: TicketSidebarProps) {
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

  const [statusId, setStatusId] = useState(ticket.statusId);
  const [assigneeId, setAssigneeId] = useState<string | null>(
    ticket.assigneeId ?? null,
  );
  const [priority, setPriority] = useState<TicketPriority>(ticket.priority);
  const [dueDate, setDueDate] = useState<Date | undefined>(() =>
    parseOptionalDate(ticket.dueDate),
  );

  useEffect(() => {
    setStatusId(ticket.statusId);
    setAssigneeId(ticket.assigneeId ?? null);
    setPriority(ticket.priority);
    setDueDate(parseOptionalDate(ticket.dueDate));
  }, [ticket]);

  const statusOptions: StatusOption[] =
    statusesRes?.data?.map((s) => ({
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

  const selectedStatus: StatusOption =
    statusOptions.find((s) => s.id === statusId) ?? {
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

  // TODO(api): integrate PATCH /api/tickets/{ticketCode} (updateTicketMutation)
  // when Save Changes action is ready.

  return (
    <Card>
      <CardContent>
        <div className="space-y-4 pt-6">
          <SidebarDropdownField
            label="Status"
            value={selectedStatus}
            options={statusOptions}
            getOptionKey={(option) => option.id}
            onSelect={(option) => setStatusId(option.id)}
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
            label="Assignee"
            value={selectedAssignee}
            options={memberOptions}
            getOptionKey={(member) => member?.userId ?? "unassigned"}
            onSelect={(member) => setAssigneeId(member?.userId ?? null)}
            renderItem={(member) => <MemberBadge member={member} />}
          />

          <SidebarField label="Reporter">
            <MemberBadge member={reporter} emptyLabel="Unknown" />
          </SidebarField>

          <SidebarDropdownField
            label="Priority"
            value={priority}
            options={PRIORITY_OPTIONS}
            getOptionKey={(option) => option}
            onSelect={setPriority}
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
            onSelect={setDueDate}
          />
        </div>
      </CardContent>
    </Card>
  );
}
