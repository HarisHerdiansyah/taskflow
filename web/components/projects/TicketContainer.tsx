"use client";

import { useDroppable } from "@dnd-kit/core";
import type {
  BoardStatusResponse,
  ProjectTicketResponse,
} from "@/lib/api/generated";
import { cn } from "@/lib/utils";
import TicketCard from "./TicketCard";

interface TicketContainerProps {
  workflow: BoardStatusResponse;
  tickets: ProjectTicketResponse[];
  disabled?: boolean;
  pendingTicketCode?: string;
}

export default function TicketContainer({
  workflow,
  tickets,
  disabled = false,
  pendingTicketCode,
}: TicketContainerProps) {
  const { setNodeRef, isOver } = useDroppable({
    id: workflow.id,
    data: { workflow },
    disabled,
  });

  return (
    <div
      ref={setNodeRef}
      className={cn(
        "bg-gray-200 p-2 min-h-[calc(100vh-13rem)] w-[272px] shrink-0 space-y-2 transition-colors rounded-md",
        isOver && "bg-gray-300",
      )}
    >
      <div
        className="w-full px-2.5 py-1.5 rounded-sm flex justify-between items-center"
        style={{ backgroundColor: workflow.colorHex }}
      >
        <p className="text-sm font-semibold text-white">{workflow.status}</p>
        <span className="text-xs font-medium text-white/90">
          {tickets.length}
        </span>
      </div>
      {tickets.map((ticket) => (
        <TicketCard
          key={ticket.id}
          ticket={ticket}
          disabled={disabled || pendingTicketCode === ticket.code}
        />
      ))}
    </div>
  );
}
