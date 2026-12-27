"use client";

import { toast } from "sonner";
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
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiClient } from "@/lib/api/client";
import {
  getProjectTicketsOptions,
  getProjectTicketsQueryKey,
  getTicketDetailQueryKey,
  updateTicketMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface KanbanBoardProps {
  codePrefix: string;
}

export default function KanbanBoard({ codePrefix }: KanbanBoardProps) {
  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: { distance: 5 },
    }),
  );

  const queryClient = useQueryClient();

  const { data } = useQuery({
    ...getProjectTicketsOptions({ path: { codePrefix }, client: apiClient }),
  });

  const boardKey = getProjectTicketsQueryKey({
    client: apiClient,
    path: { codePrefix },
  });

  const workflows = data?.data?.workflows ?? ([] as BoardStatusResponse[]);
  const ticketsByStatus =
    data?.data?.tickets ?? ({} as Record<string, ProjectTicketResponse[]>);

  const updateTicketMutate = useMutation({
    ...updateTicketMutation({ client: apiClient }),
    onMutate: async (variables) => {
      await queryClient.cancelQueries({ queryKey: boardKey });

      const previousData = queryClient.getQueryData<typeof data>(boardKey);
      if (!previousData?.data) {
        return;
      }

      const actualData = previousData.data;
      const targetWorkflow = workflows.find(
        (w) => w.id === variables.body.statusId,
      );
      if (!targetWorkflow) return;

      const allTickets = Object.values(actualData.tickets).flat();
      const ticket = allTickets.find(
        (t) => t.code === variables.path.ticketCode,
      );
      if (!ticket) return;

      const copiedData = {
        ...actualData,
        tickets: {
          ...actualData.tickets,
          [ticket.status]: actualData.tickets[ticket.status].filter(
            (t) => t.code !== variables.path.ticketCode,
          ),
          [targetWorkflow.status]: actualData.tickets[targetWorkflow.status]
            ? [...actualData.tickets[targetWorkflow.status]]
            : [],
        },
      };

      copiedData.tickets[targetWorkflow.status].push({
        ...ticket,
        status: targetWorkflow.status,
      });

      queryClient.setQueryData(boardKey, {
        ...previousData,
        data: copiedData,
      });

      return { previousData };
    },
    onSuccess: async (res, variable) => {
      const detailKey = getTicketDetailQueryKey({
        client: apiClient,
        path: { ticketCode: variable.path.ticketCode },
      });
      if (res?.data) {
        queryClient.setQueryData(detailKey, res);
      } else {
        await queryClient.invalidateQueries({ queryKey: detailKey });
      }
      await queryClient.invalidateQueries({
        queryKey: boardKey,
      });
      toast.success(res.message ?? "Status updated.");
    },
    onError: (error, _, context) => {
      if (context?.previousData) {
        queryClient.setQueryData(boardKey, context.previousData);
      }
      toast.error(error.message ?? "Something went wrong. Try again later.");
    },
  });

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over) return;

    const ticket = active.data.current?.ticket as
      ProjectTicketResponse | undefined;
    const targetWorkflow = workflows.find((w) => w.id === String(over.id));
    if (!ticket || !targetWorkflow || ticket.status === targetWorkflow.status) {
      return;
    }

    updateTicketMutate.mutate({
      path: { ticketCode: ticket.code },
      body: { statusId: targetWorkflow.id, version: ticket.version },
    });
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
