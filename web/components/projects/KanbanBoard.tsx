"use client";

import {
  DndContext,
  type DragEndEvent,
  PointerSensor,
  useSensor,
  useSensors,
} from "@dnd-kit/core";
import type {
  BoardStatusResponse,
  ProjectTicketResponse,
} from "@/lib/api/generated";
import TicketContainer from "./TicketContainer";
import { useQuery } from "@tanstack/react-query";
import { apiClient } from "@/lib/api/client";
import { getProjectTicketsOptions } from "@/lib/api/generated/@tanstack/react-query.gen";

interface KanbanBoardProps {
  codePrefix: string;
}

export default function KanbanBoard({ codePrefix }: KanbanBoardProps) {
  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: { distance: 5 },
    }),
  );

  const { data } = useQuery({
    ...getProjectTicketsOptions({ path: { codePrefix }, client: apiClient }),
  });

  const workflows = data?.data?.workflows ?? ([] as BoardStatusResponse[]);
  const ticketsByStatus =
    data?.data?.tickets ?? ({} as Record<string, ProjectTicketResponse[]>);

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over) return;

    const ticket = active.data.current?.ticket as
      ProjectTicketResponse | undefined;
    const targetWorkflow = workflows.find((w) => w.id === String(over.id));
    if (!ticket || !targetWorkflow || ticket.status === targetWorkflow.status) {
      return;
    }

    // TODO(api): call PATCH /api/tickets/{ticketCode} (updateTicketMutation)
    // with { path: { ticketCode: ticket.code }, body: { statusId: targetWorkflow.id } }
    // and invalidate/update getProjectTicketsQueryKey({ client: apiClient, path: { codePrefix } })
    void codePrefix;
  };

  return (
    <DndContext sensors={sensors} onDragEnd={handleDragEnd}>
      <div className="overflow-x-auto px-4 md:px-6 lg:px-12 py-6 mb-20">
        <div className="flex w-max min-w-full gap-6">
          {workflows.map((workflow) => (
            <TicketContainer
              key={workflow.id}
              workflow={workflow}
              tickets={ticketsByStatus[workflow.status] ?? []}
            />
          ))}
        </div>
      </div>
    </DndContext>
  );
}
