"use client";

import { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { format } from "date-fns";
import {
  ChevronLeft,
  ChevronRight,
  EyeOff,
  Loader2,
  SlidersHorizontal,
} from "lucide-react";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import { getProjectTicketListOptions } from "@/lib/api/generated/@tanstack/react-query.gen";
import { PRIORITY_META } from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";

const PAGE_SIZE = 10;

interface ProjectTicketsTableProps {
  codePrefix: string;
}

export default function ProjectTicketsTable({
  codePrefix,
}: ProjectTicketsTableProps) {
  const [page, setPage] = useState(0);

  const { data, isPending, isFetching, isPlaceholderData, isError, error } =
    useQuery({
      ...getProjectTicketListOptions({
        client: apiClient,
        path: { codePrefix },
        query: { page, size: PAGE_SIZE },
      }),
      placeholderData: keepPreviousData,
    });

  const pageData = data?.data;
  const items = pageData?.items ?? [];
  const totalItems = pageData?.totalItems ?? 0;
  const totalPages = pageData?.totalPages ?? 0;
  const rangeStart = totalItems === 0 ? 0 : pageData!.page * pageData!.size + 1;
  const rangeEnd =
    totalItems === 0 ? 0 : pageData!.page * pageData!.size + items.length;
  const now = new Date();

  return (
    <section className="px-4 md:px-6 lg:px-12 pb-10 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="text-sm font-medium text-muted-foreground">
            All Project Tickets
          </span>
          {totalItems > 0 && (
            <Badge variant="secondary" className="text-xs font-medium">
              {totalItems}
            </Badge>
          )}
          {isFetching && isPlaceholderData && (
            <Loader2 className="h-4 w-4 animate-spin text-muted-foreground" />
          )}
        </div>

        {/* TODO: Add search input and advanced filters (sprint, status, priority, assignee) */}
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-8 text-xs text-muted-foreground"
            disabled
            title="Search & advanced filters coming soon"
          >
            <SlidersHorizontal className="h-3.5 w-3.5" />
            Filter (TODO)
          </Button>
        </div>
      </div>

      {isPending ? (
        <div className="flex justify-center rounded-md border py-12">
          <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
        </div>
      ) : isError ? (
        <div className="rounded-md border py-8 text-center text-sm text-destructive">
          {getApiErrorMessage(error, "Failed to load project tickets.")}
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-md border py-10 text-center text-sm text-muted-foreground">
          No tickets found in this project yet.
        </div>
      ) : (
        <>
          <div className="rounded-md border overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-[150px]">Sprint</TableHead>
                  <TableHead className="w-[110px]">Code</TableHead>
                  <TableHead>Title</TableHead>
                  <TableHead className="w-[140px]">Status</TableHead>
                  <TableHead className="w-[120px]">Priority</TableHead>
                  <TableHead className="w-[150px]">Assignee</TableHead>
                  <TableHead className="w-[150px]">Reporter</TableHead>
                  <TableHead className="w-[130px]">Due Date</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody
                className={cn(
                  isPlaceholderData && "opacity-60 transition-opacity",
                )}
              >
                {items.map((ticket) => {
                  const {
                    label: priorityLabel,
                    icon: PriorityIcon,
                    colorClass: priorityColorClass,
                  } = PRIORITY_META[ticket.priority];
                  const dueDate = new Date(ticket.dueDate);
                  const isOverdue = dueDate < now;

                  return (
                    <TableRow key={ticket.id}>
                      <TableCell>
                        {ticket.sprint ? (
                          <Badge
                            variant="outline"
                            className="max-w-[140px] truncate font-normal"
                            title={ticket.sprint}
                          >
                            {ticket.sprint}
                          </Badge>
                        ) : (
                          <Badge
                            variant="secondary"
                            className="font-mono text-[11px] tracking-wide"
                          >
                            BACKLOG
                          </Badge>
                        )}
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/tickets/${ticket.code}`}
                          className="font-mono text-xs font-medium hover:underline"
                        >
                          {ticket.code}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-2 min-w-[180px] max-w-[340px]">
                          <Link
                            href={`/tickets/${ticket.code}`}
                            className="font-medium hover:underline truncate"
                            title={ticket.title}
                          >
                            {ticket.title}
                          </Link>
                          {!ticket.isVisibleToMember && (
                            <Badge
                              variant="outline"
                              className="shrink-0 gap-1 text-[10px] text-muted-foreground"
                              title="Hidden from regular project members"
                            >
                              <EyeOff className="h-3 w-3" />
                              Hidden
                            </Badge>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        <Badge
                          className="border-transparent text-white"
                          style={{ backgroundColor: ticket.statusColorHex }}
                        >
                          {ticket.status}
                        </Badge>
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-1.5">
                          <PriorityIcon
                            className={cn(
                              "h-4 w-4 shrink-0",
                              priorityColorClass,
                            )}
                          />
                          <span className="text-sm">{priorityLabel}</span>
                        </div>
                      </TableCell>
                      <TableCell>
                        <span
                          className={cn(
                            "text-sm",
                            !ticket.assignee && "text-muted-foreground",
                          )}
                        >
                          {ticket.assignee ?? "Unassigned"}
                        </span>
                      </TableCell>
                      <TableCell>
                        <span
                          className={cn(
                            "text-sm",
                            !ticket.reporter && "text-muted-foreground",
                          )}
                        >
                          {ticket.reporter ?? "Unknown"}
                        </span>
                      </TableCell>
                      <TableCell>
                        <span
                          className={cn(
                            "text-sm whitespace-nowrap",
                            isOverdue && "text-destructive font-medium",
                          )}
                        >
                          {format(dueDate, "dd MMM yyyy")}
                        </span>
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </div>

          {totalItems > 0 && (
            <div className="flex flex-wrap items-center justify-between gap-3 text-sm text-muted-foreground">
              <span>
                Showing {rangeStart}–{rangeEnd} of {totalItems} tickets
              </span>
              {totalPages > 1 && pageData && (
                <div className="flex items-center gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={!pageData.hasPrevious || isFetching}
                    onClick={() => setPage((prev) => Math.max(0, prev - 1))}
                  >
                    <ChevronLeft className="h-4 w-4" />
                    Previous
                  </Button>
                  <span className="px-1 text-xs">
                    Page {pageData.page + 1} of {pageData.totalPages}
                  </span>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={
                      !pageData.hasNext || isPlaceholderData || isFetching
                    }
                    onClick={() => setPage((prev) => prev + 1)}
                  >
                    Next
                    <ChevronRight className="h-4 w-4" />
                  </Button>
                </div>
              )}
            </div>
          )}
        </>
      )}
    </section>
  );
}
