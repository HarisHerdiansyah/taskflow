"use client";

import { useQuery } from "@tanstack/react-query";
import { Archive, Loader2 } from "lucide-react";
import { projectInfoQueryOptions } from "@/components/projects/queries";
import { Card, CardContent } from "@/components/ui/card";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import { getTicketDetailOptions } from "@/lib/api/generated/@tanstack/react-query.gen";
import TicketDetail from "./TicketDetail";
import TicketSidebar from "./TicketSidebar";
import TicketComments from "./TicketComment";

const mockComments = [
  {
    id: "mock-comment-1",
    author: {
      name: "Alya Pratama",
      email: "alya@example.com",
      avatar: "/placeholder.svg?height=40&width=40",
    },
    content: "Saya sudah mulai mengerjakan tiket ini.",
    created: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
  },
  {
    id: "mock-comment-2",
    author: {
      name: "Rizky Saputra",
      email: "rizky@example.com",
      avatar: "/placeholder.svg?height=40&width=40",
    },
    content: "Siap, saya akan cek hasilnya setelah selesai.",
    created: new Date(Date.now() - 30 * 60 * 1000).toISOString(),
  },
];

interface TicketPageContentProps {
  ticketCode: string;
}

/** Fetches ticket info by code and renders the detail and sidebar layout. */
export default function TicketPageContent({
  ticketCode,
}: TicketPageContentProps) {
  const { data, isPending, isError, error } = useQuery(
    getTicketDetailOptions({
      client: apiClient,
      path: { ticketCode },
    }),
  );

  const projectCodePrefix = data?.data?.projectCodePrefix;
  const { data: projectInfoRes } = useQuery({
    ...projectInfoQueryOptions(projectCodePrefix ?? ""),
    enabled: Boolean(projectCodePrefix),
  });
  const isArchived = projectInfoRes?.data?.status === "archived";

  if (isPending) {
    return (
      <div className="mt-8 flex justify-center py-12">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  const ticket = data?.data;
  if (isError || !ticket) {
    return (
      <Card className="mt-4">
        <CardContent className="py-8 text-center text-sm text-destructive">
          {getApiErrorMessage(error, "Failed to load ticket details.")}
        </CardContent>
      </Card>
    );
  }

  return (
    <div className="mt-2 mb-16">
      {isArchived && (
        <div className="mb-4 flex items-center gap-2 rounded-md border border-slate-300 bg-slate-100 px-3 py-2 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300">
          <Archive className="h-4 w-4 shrink-0" />
          <span>
            This project is archived and currently in read-only mode.
          </span>
        </div>
      )}
      <div className="grid grid-cols-3 gap-4">
        <TicketDetail
          code={ticket.code}
          projectCodePrefix={ticket.projectCodePrefix}
          title={ticket.title}
          description={ticket.description}
          version={ticket.version}
          isVisibleToMember={ticket.isVisibleToMember}
          readOnly={isArchived}
        />
        <TicketSidebar ticket={ticket} readOnly={isArchived} />
        <TicketComments comments={mockComments} />
      </div>
    </div>
  );
}
