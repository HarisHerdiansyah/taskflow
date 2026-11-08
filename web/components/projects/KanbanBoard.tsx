"use client";

import { DndContext, DragEndEvent } from "@dnd-kit/core";
import { useImmer } from "use-immer";
import { toast } from "sonner";
import { CURRENT_ROLE } from "@/lib/mock-session";
import TicketContainer from "./TicketContainer";
import {
  TICKET_STATUSES,
  TicketStatus,
  canTransition,
} from "@/lib/ticket-status";

type Ticket = { id: string; title: string; status: TicketStatus };

const INITIAL_TICKETS: Ticket[] = [
  {
    id: "a095fd00-b0f8-4bba-ac17-09963997ec28",
    title: "[MEP-101] API Integration Java",
    status: "TODO",
  },
  {
    id: "0b95839a-99e7-4740-a53f-3306efd95dcd",
    title: "[MEP-121] Cron Job Setup",
    status: "IN_PROGRESS",
  },
  {
    id: "5a339048-c6d8-49e1-8e04-c963628de717",
    title: "[MEP-151] PubSub API",
    status: "DONE",
  },
  {
    id: "b76b29c6-42f9-437c-8901-9070e1e2a147",
    title: "[MEP-130] Data Stream",
    status: "IN_REVIEW",
  },
];

export default function KanbanBoard() {
  const [tickets, setTickets] = useImmer<Ticket[]>(INITIAL_TICKETS);

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over) return;

    const ticketId = active.id as string;
    const target = over.id as TicketStatus;
    const ticket = tickets.find((t) => t.id === ticketId);
    if (!ticket || ticket.status === target) return;

    const result = canTransition(ticket.status, target, CURRENT_ROLE);
    if (!result.ok) {
      if (result.reason) toast.error(result.reason);
      return;
    }

    setTickets((draft) => {
      const t = draft.find((x) => x.id === ticketId);
      if (t) t.status = target;
    });
  };

  return (
    <DndContext onDragEnd={handleDragEnd}>
      <div className="overflow-x-auto px-4 md:px-6 lg:px-12 py-6 mb-20">
        <div className="flex w-max min-w-full gap-6">
          {TICKET_STATUSES.map((status) => (
            <TicketContainer
              key={status}
              status={status}
              tickets={tickets.filter((t) => t.status === status)}
              canDragClosed={CURRENT_ROLE === "MAINTAINER"}
            />
          ))}
        </div>
      </div>
    </DndContext>
  );
}
