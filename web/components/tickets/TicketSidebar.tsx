"use client";

import { useState, type ReactNode } from "react";
import { ChevronDown, ChevronsUp, ChevronUp, Minus } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import {
  STATUS_COLOR,
  STATUS_LABEL,
  TICKET_STATUSES,
  type TicketStatus,
} from "@/lib/ticket-status";
import { cn } from "@/lib/utils";
import {
  MemberBadge,
  SidebarDatePickerField,
  SidebarDropdownField,
  SidebarField,
  type TicketMember,
} from "./TicketSidebarFields";

interface TicketSidebarProps {
  ticket: {
    status?: string;
    priority: string;
    type: string;
    reporter: TicketMember;
    assignee: TicketMember;
    dueDate?: string;
  };
}

const PRIORITY_OPTIONS = ["CRITICAL", "HIGH", "MEDIUM", "LOW"] as const;
type Priority = (typeof PRIORITY_OPTIONS)[number];

const PRIORITY_ICONS: Record<Priority, ReactNode> = {
  CRITICAL: <ChevronsUp className="h-4 w-4 text-red-500" />,
  HIGH: <ChevronUp className="h-4 w-4 text-orange-500" />,
  MEDIUM: <Minus className="h-4 w-4 text-yellow-500" />,
  LOW: <ChevronDown className="h-4 w-4 text-blue-500" />,
};

const TEAM_MEMBERS: TicketMember[] = [
  {
    name: "John Doe",
    email: "john.doe@example.com",
    avatar: "/placeholder.svg?height=40&width=40",
  },
  {
    name: "Jane Smith",
    email: "jane.smith@example.com",
    avatar: "/placeholder.svg?height=40&width=40",
  },
  {
    name: "Alex Johnson",
    email: "alex.johnson@example.com",
    avatar: "/placeholder.svg?height=40&width=40",
  },
  {
    name: "Sarah Williams",
    email: "sarah.williams@example.com",
    avatar: "/placeholder.svg?height=40&width=40",
  },
];

function normalizeStatus(raw?: string): TicketStatus {
  const normalized = raw?.trim().toUpperCase().replace(/\s+/g, "_");
  return TICKET_STATUSES.includes(normalized as TicketStatus)
    ? (normalized as TicketStatus)
    : "TODO";
}

function normalizePriority(raw: string): Priority {
  const normalized = raw.trim().toUpperCase();
  return PRIORITY_OPTIONS.includes(normalized as Priority)
    ? (normalized as Priority)
    : "MEDIUM";
}

function parseOptionalDate(raw?: string): Date | undefined {
  if (!raw) return undefined;
  const parsed = new Date(raw);
  return Number.isNaN(parsed.getTime()) ? undefined : parsed;
}

export default function TicketSidebar({ ticket }: TicketSidebarProps) {
  const [status, setStatus] = useState<TicketStatus>(() =>
    normalizeStatus(ticket.status),
  );
  const [priority, setPriority] = useState<Priority>(() =>
    normalizePriority(ticket.priority),
  );
  const [assignee, setAssignee] = useState<TicketMember>(ticket.assignee);
  const [dueDate, setDueDate] = useState<Date | undefined>(() =>
    parseOptionalDate(ticket.dueDate),
  );

  return (
    <Card>
      <CardContent>
        <div className="space-y-4 pt-6">
          <SidebarDropdownField
            label="Status"
            value={status}
            options={TICKET_STATUSES}
            getOptionKey={(option) => option}
            onSelect={setStatus}
            renderItem={(option) => (
              <>
                <span
                  className={cn(
                    "inline-block h-2 w-2 rounded-full",
                    STATUS_COLOR[option],
                  )}
                />
                <span className="text-sm">{STATUS_LABEL[option]}</span>
              </>
            )}
          />

          <SidebarDropdownField
            label="Assignee"
            value={assignee}
            options={TEAM_MEMBERS}
            getOptionKey={(member) => member.email}
            onSelect={setAssignee}
            renderItem={(member) => <MemberBadge member={member} />}
          />

          <SidebarField label="Reporter">
            <MemberBadge member={ticket.reporter} />
          </SidebarField>

          <SidebarDropdownField
            label="Priority"
            value={priority}
            options={PRIORITY_OPTIONS}
            getOptionKey={(option) => option}
            onSelect={setPriority}
            renderItem={(option) => (
              <>
                {PRIORITY_ICONS[option]}
                <span className="text-sm">{option}</span>
              </>
            )}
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
