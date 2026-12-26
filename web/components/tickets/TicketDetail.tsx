"use client";

import ReactMarkdown from "react-markdown";
import { Card, CardContent } from "@/components/ui/card";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";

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
  history?: HistoryEntry[];
}

export default function TicketDetail({
  code,
  title,
  description,
  history = [],
}: TicketDetailProps) {
  return (
    <Card className="col-span-2">
      <CardContent className="space-y-6">
        <Tabs defaultValue="details">
          <TabsList>
            <TabsTrigger value="details">Details</TabsTrigger>
            <TabsTrigger value="history">History</TabsTrigger>
          </TabsList>

          <TabsContent value="details" className="space-y-4 pt-4">
            <h2 className="text-2xl font-semibold">
              [{code}] {title}
            </h2>

            <div className="tiptap text-sm">
              <ReactMarkdown>{description}</ReactMarkdown>
            </div>
          </TabsContent>

          <TabsContent value="history" className="space-y-4 pt-4">
            <h2 className="text-2xl font-semibold">
              [{code}] {title}
            </h2>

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
