"use client";

import { Columns3, Table2 } from "lucide-react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import KanbanBoard from "./KanbanBoard";
import ProjectTicketsTable from "./ProjectTicketsTable";

interface ProjectBoardTabsProps {
  codePrefix: string;
}

export default function ProjectBoardTabs({
  codePrefix,
}: ProjectBoardTabsProps) {
  return (
    <Tabs defaultValue="kanban" className="gap-3">
      <div className="px-4 md:px-6 lg:px-12">
        <TabsList>
          <TabsTrigger value="kanban">
            <Columns3 className="h-4 w-4" />
            Kanban Board
          </TabsTrigger>
          <TabsTrigger value="table">
            <Table2 className="h-4 w-4" />
            All Tickets
          </TabsTrigger>
        </TabsList>
      </div>

      <TabsContent value="kanban">
        <KanbanBoard codePrefix={codePrefix} />
      </TabsContent>
      <TabsContent value="table">
        <ProjectTicketsTable codePrefix={codePrefix} />
      </TabsContent>
    </Tabs>
  );
}
