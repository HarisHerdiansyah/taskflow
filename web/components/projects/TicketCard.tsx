"use client";

import { useDraggable } from "@dnd-kit/core";
import { format } from "date-fns";
import { CalendarDays } from "lucide-react";
import Link from "next/link";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import type { ProjectTicketResponse } from "@/lib/api/generated";
import { PRIORITY_META } from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";

interface TicketCardProps {
  ticket: ProjectTicketResponse;
  disabled?: boolean;
  isOverlay?: boolean;
}

export default function TicketCard({
  ticket,
  disabled = false,
  isOverlay = false,
}: TicketCardProps) {
  const { attributes, listeners, setNodeRef, isDragging } = useDraggable({
    id: ticket.code,
    data: { ticket },
    disabled: Boolean(disabled || isOverlay),
  });

  const {
    label: priorityLabel,
    icon: PriorityIcon,
    colorClass: priorityColorClass,
  } = PRIORITY_META[ticket.priority];

  const assigneeInitial = ticket.assignee
    ? ticket.assignee.charAt(0).toUpperCase()
    : "?";
  const assigneeTooltip = ticket.assignee ?? "Unassigned";
  const formattedDueDate = format(new Date(ticket.dueDate), "dd-MM-yyyy");

  return (
    <div
      className={cn(
        "w-full h-[150px] bg-white p-3 rounded-md flex flex-col justify-between",
        isOverlay && "shadow-lg cursor-grabbing ring-1 ring-black/5",
        !isOverlay && !disabled && "cursor-grab",
        !isOverlay && isDragging && "opacity-30",
        !isOverlay && disabled && "cursor-default",
      )}
      ref={isOverlay ? undefined : setNodeRef}
      {...(isOverlay ? {} : listeners)}
      {...(isOverlay ? {} : attributes)}
    >
      <Link href={`/tickets/${ticket.code}`}>
        <h3 className="line-clamp-2 hover:underline cursor-pointer">
          [{ticket.code}] {ticket.title}
        </h3>
      </Link>
      <div className="flex justify-between items-end">
        <div className="space-y-0.5">
          <p className="text-xs">Assigned To:</p>
          <Tooltip>
            <TooltipTrigger asChild>
              <Avatar className="h-[38px] w-[38px] hover:cursor-pointer">
                <AvatarFallback className="text-sm font-medium">
                  {assigneeInitial}
                </AvatarFallback>
              </Avatar>
            </TooltipTrigger>
            <TooltipContent side="right">
              <p>{assigneeTooltip}</p>
            </TooltipContent>
          </Tooltip>
        </div>
        <div className="flex flex-col gap-0.5 items-end">
          <div className="flex items-center gap-1">
            <PriorityIcon className={cn("h-5 w-5", priorityColorClass)} />
            <p className="text-sm">{priorityLabel}</p>
          </div>
          <div className="flex justify-start items-center gap-1">
            <CalendarDays size={14} className="text-gray-800" />
            <p className="text-sm">{formattedDueDate}</p>
          </div>
        </div>
      </div>
    </div>
  );
}
