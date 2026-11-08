"use client";

import { useDroppable } from "@dnd-kit/core";
import TicketCard from "./TicketCard";
import { STATUS_COLOR, STATUS_LABEL, TicketStatus } from "@/lib/ticket-status";
import { cn } from "@/lib/utils";

type TicketContainerProps = {
  status: TicketStatus;
  tickets: { id: string; title: string; status: TicketStatus }[];
  canDragClosed: boolean;
};

export default function TicketContainer({
  status,
  tickets,
  canDragClosed,
}: TicketContainerProps) {
  const { setNodeRef, isOver } = useDroppable({
    id: status,
    data: { status },
  });

  return (
    <div
      ref={setNodeRef}
      className={cn(
        "bg-gray-200 p-2 h-screen min-w-[300px] shrink-0 space-y-2 transition-colors",
        isOver && "bg-gray-300"
      )}
    >
      <div
        className={cn(
          "w-full p-2 flex justify-between items-center",
          STATUS_COLOR[status]
        )}
      >
        <p className="text-white font-semibold">{STATUS_LABEL[status]}</p>
        <span className="text-white text-sm">{tickets.length}</span>
      </div>
      {tickets.map((tx) => (
        <TicketCard
          key={tx.id}
          id={tx.id}
          title={tx.title}
          status={tx.status}
          locked={tx.status === "CLOSED" && !canDragClosed}
        />
      ))}
    </div>
  );
}
