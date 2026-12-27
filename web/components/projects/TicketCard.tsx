"use client";

import { useDraggable } from "@dnd-kit/core";
import { format } from "date-fns";
import { CalendarDays, EyeOff } from "lucide-react";
import Link from "next/link";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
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
        "w-full min-h-[104px] bg-white p-2.5 gap-2.5 rounded-md border border-black/5 shadow-xs flex flex-col justify-between",
        !ticket.isVisibleToMember && "bg-slate-50 border-dashed border-slate-300",
        isOverlay && "shadow-lg cursor-grabbing ring-1 ring-black/5",
        !isOverlay && !disabled && "cursor-grab",
        !isOverlay && isDragging && "opacity-30",
        !isOverlay && disabled && "cursor-default",
      )}
      ref={isOverlay ? undefined : setNodeRef}
      {...(isOverlay ? {} : listeners)}
      {...(isOverlay ? {} : attributes)}
    >
      <div className="space-y-1">
        {!ticket.isVisibleToMember && (
          <Badge
            variant="secondary"
            className="w-fit gap-1 px-1.5 py-0 text-[10px] font-medium"
          >
            <EyeOff className="h-3 w-3" />
            Hidden
          </Badge>
        )}
        <Link href={`/tickets/${ticket.code}`} className="block">
          <h3 className="text-sm font-medium leading-snug line-clamp-2 hover:underline cursor-pointer">
            [{ticket.code}] {ticket.title}
          </h3>
        </Link>
      </div>
      <div className="flex justify-between items-end">
        <div className="space-y-0.5">
          <p className="text-[11px] text-muted-foreground">Assigned To:</p>
          <Tooltip>
            <TooltipTrigger asChild>
              <Avatar className="h-7 w-7 hover:cursor-pointer">
                <AvatarFallback className="text-xs font-medium">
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
            <PriorityIcon className={cn("h-4 w-4", priorityColorClass)} />
            <p className="text-xs">{priorityLabel}</p>
          </div>
          <div className="flex justify-start items-center gap-1">
            <CalendarDays size={12} className="text-muted-foreground" />
            <p className="text-xs text-muted-foreground">{formattedDueDate}</p>
          </div>
        </div>
      </div>
    </div>
  );
}
