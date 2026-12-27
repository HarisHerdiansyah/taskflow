"use client";

import { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { format } from "date-fns";
import { ChevronLeft, ChevronRight, Loader2 } from "lucide-react";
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
import { getMyActiveTicketsOptions } from "@/lib/api/generated/@tanstack/react-query.gen";
import { PRIORITY_META } from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";

const PAGE_SIZE = 10;

export default function MyActiveTicketsTable() {
  const [page, setPage] = useState(0);

  const { data, isPending, isFetching, isPlaceholderData, isError, error } =
    useQuery({
      ...getMyActiveTicketsOptions({
        client: apiClient,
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
    <section className="space-y-4">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <h2 className="text-xl font-semibold">My Active Tickets</h2>
          {totalItems > 0 && (
            <Badge variant="secondary" className="text-xs font-medium">
              {totalItems}
            </Badge>
          )}
          {isFetching && isPlaceholderData && (
            <Loader2 className="h-4 w-4 animate-spin text-muted-foreground" />
          )}
        </div>
      </div>

      {isPending ? (
        <div className="flex justify-center rounded-md border py-12">
          <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
        </div>
      ) : isError ? (
        <div className="rounded-md border py-8 text-center text-sm text-destructive">
          {getApiErrorMessage(error, "Failed to load active tickets.")}
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-md border py-8 text-center text-sm text-muted-foreground">
          You have no active tickets assigned right now.
        </div>
      ) : (
        <>
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-[120px]">Code</TableHead>
                  <TableHead>Title</TableHead>
                  <TableHead className="w-[150px]">Status</TableHead>
                  <TableHead className="w-[130px]">Priority</TableHead>
                  <TableHead className="w-[140px]">Due Date</TableHead>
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
                    <TableRow key={ticket.code}>
                      <TableCell>
                        <Link
                          href={`/tickets/${ticket.code}`}
                          className="font-mono text-xs font-medium hover:underline"
                        >
                          {ticket.code}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/tickets/${ticket.code}`}
                          className="font-medium hover:underline line-clamp-1 max-w-[360px] block"
                        >
                          {ticket.title}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <Badge variant="secondary">{ticket.status}</Badge>
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-1.5">
                          <PriorityIcon
                            className={cn("h-4 w-4 shrink-0", priorityColorClass)}
                          />
                          <span className="text-sm">{priorityLabel}</span>
                        </div>
                      </TableCell>
                      <TableCell>
                        <span
                          className={cn(
                            "text-sm",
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
