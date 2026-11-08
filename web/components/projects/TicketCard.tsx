"use client";

import { useDraggable } from "@dnd-kit/core";
import Link from "next/link";
import { TicketStatus } from "@/lib/ticket-status";
import { cn } from "@/lib/utils";

type TicketCardProps = {
  id: string;
  title: string;
  status: TicketStatus;
  locked?: boolean;
};

export default function TicketCard({
  id,
  title,
  status,
  locked = false,
}: TicketCardProps) {
  const { attributes, listeners, setNodeRef, transform } = useDraggable({
    id,
    disabled: locked,
    data: { ticketId: id, title, status },
  });

  const style = transform
    ? {
        transform: `translate(${transform.x}px, ${transform.y}px)`,
      }
    : undefined;

  return (
    <div
      className={cn(
        "w-full h-[150px] bg-white p-3 rounded-md flex flex-col justify-between",
        locked ? "cursor-not-allowed opacity-70" : "cursor-grab"
      )}
      ref={setNodeRef}
      style={style}
      {...listeners}
      {...attributes}
    >
      <Link href={`/tickets/${id}`}>
        <h3 className="line-clamp-2 hover:underline cursor-pointer">{title}</h3>
      </Link>
      <div className="flex justify-between items-center">
        <div className="flex items-center gap-2">
          <p>Assignee:</p>
          <div className="w-[38px] h-[38px] bg-red-300 rounded-full"></div>
        </div>
        <p>Critical</p>
      </div>
    </div>
  );
}
