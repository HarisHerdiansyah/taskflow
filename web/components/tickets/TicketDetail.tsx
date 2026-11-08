"use client";

import { useState } from "react";
import { toast } from "sonner";
import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  STATUS_COLOR,
  STATUS_LABEL,
  TICKET_STATUSES,
  TicketStatus,
  canTransition,
} from "@/lib/ticket-status";
import { CURRENT_ROLE } from "@/lib/mock-session";
import { cn } from "@/lib/utils";

type HistoryEntry = {
  id: string;
  user: string;
  action: string;
  oldValue: string;
  newValue: string;
  createdAt: string;
};

interface TicketDetailProps {
  code: string;
  title: string;
  description: string;
  initialStatus: TicketStatus;
  initialDeliverable?: string;
  history: HistoryEntry[];
}

export default function TicketDetail({
  code,
  title,
  description,
  initialStatus,
  initialDeliverable = "",
  history: initialHistory,
}: TicketDetailProps) {
  const [status, setStatus] = useState<TicketStatus>(initialStatus);
  const [deliverable, setDeliverable] = useState(initialDeliverable);
  const [history, setHistory] = useState(initialHistory);

  const log = (action: string, oldValue: string, newValue: string) =>
    setHistory((h) => [
      {
        id: `h-${Date.now()}`,
        user: "John Doe",
        action,
        oldValue,
        newValue,
        createdAt: new Date().toISOString(),
      },
      ...h,
    ]);

  const changeStatus = (next: TicketStatus) => {
    const result = canTransition(status, next, CURRENT_ROLE);
    if (!result.ok) {
      if (result.reason) toast.error(result.reason);
      return;
    }
    log("STATUS_CHANGED", STATUS_LABEL[status], STATUS_LABEL[next]);
    setStatus(next);
  };

  const isClosed = status === "CLOSED";
  const canReopen = isClosed && CURRENT_ROLE === "MAINTAINER";

  return (
    <Card className="col-span-2">
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <CardTitle>
            <h2 className="text-2xl font-semibold">
              [{code}] {title}
            </h2>
          </CardTitle>
          <div className="flex items-center gap-2">
            {canReopen && (
              <Button
                variant="outline"
                size="sm"
                onClick={() => changeStatus("IN_PROGRESS")}
              >
                <RotateCcw className="h-4 w-4" />
                Reopen
              </Button>
            )}
            <Select
              value={status}
              onValueChange={(v) => changeStatus(v as TicketStatus)}
              disabled={isClosed && !canReopen}
            >
              <SelectTrigger className="w-[170px]">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {TICKET_STATUSES.map((s) => (
                  <SelectItem key={s} value={s}>
                    <span
                      className={cn(
                        "inline-block h-2 w-2 rounded-full",
                        STATUS_COLOR[s]
                      )}
                    />
                    {STATUS_LABEL[s]}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-6">
        <Tabs defaultValue="details">
          <TabsList>
            <TabsTrigger value="details">Details</TabsTrigger>
            <TabsTrigger value="history">History</TabsTrigger>
          </TabsList>

          <TabsContent value="details" className="space-y-6 pt-4">
            <div>
              <h3 className="font-medium">Description</h3>
              <p className="text-sm whitespace-pre-line">{description}</p>
            </div>
            <div className="space-y-2">
              <h3 className="font-medium">
                Deliverable Data{" "}
                <span className="text-xs font-normal text-muted-foreground">
                  (optional, recommended before IN REVIEW)
                </span>
              </h3>
              <div className="flex gap-2">
                <Input
                  placeholder="PR link, Figma, Google Drive, or handover notes"
                  value={deliverable}
                  onChange={(e) => setDeliverable(e.target.value)}
                />
                <Button
                  variant="secondary"
                  onClick={() => {
                    log("DELIVERABLE_UPDATED", initialDeliverable || "-", deliverable || "-");
                    toast("Deliverable data saved");
                  }}
                >
                  Save
                </Button>
              </div>
            </div>
          </TabsContent>

          <TabsContent value="history" className="pt-4">
            {history.length === 0 ? (
              <p className="text-sm text-muted-foreground">No history yet.</p>
            ) : (
              <ul className="space-y-3">
                {history.map((h) => (
                  <li key={h.id} className="text-sm border-b pb-2">
                    <span className="font-medium">{h.user}</span>{" "}
                    <span className="text-muted-foreground">
                      {h.action.toLowerCase().replaceAll("_", " ")}:
                    </span>{" "}
                    {h.oldValue} → {h.newValue}
                    <div className="text-xs text-muted-foreground">
                      {new Date(h.createdAt).toLocaleString()}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </TabsContent>
        </Tabs>
      </CardContent>
    </Card>
  );
}
