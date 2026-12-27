"use client";

import { useQuery } from "@tanstack/react-query";
import { Loader2 } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import { getTicketDetailOptions } from "@/lib/api/generated/@tanstack/react-query.gen";
import TicketDetail from "./TicketDetail";
import TicketSidebar from "./TicketSidebar";

interface TicketPageContentProps {
  ticketCode: string;
}

/** Fetches ticket info by code and renders the detail, sidebar, and comments layout. */
export default function TicketPageContent({
  ticketCode,
}: TicketPageContentProps) {
  const { data, isPending, isError, error } = useQuery(
    getTicketDetailOptions({
      client: apiClient,
      path: { ticketCode },
    }),
  );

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
    <div className="mt-2 mb-16 grid grid-cols-3 gap-4">
      <TicketDetail
        code={ticket.code}
        projectCodePrefix={ticket.projectCodePrefix}
        title={ticket.title}
        description={ticket.description}
        version={ticket.version}
      />
      <TicketSidebar ticket={ticket} />
      {/*<TicketComment comments={[]} />*/}
    </div>
  );
}
