"use client";

import { Columns3, Table2 } from "lucide-react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import KanbanBoard from "./KanbanBoard";
import ProjectTicketsTable from "./ProjectTicketsTable";
import { useSearchParams, useRouter, usePathname } from "next/navigation";

interface ProjectBoardTabsProps {
  codePrefix: string;
}

export default function ProjectBoardTabs({
  codePrefix,
}: ProjectBoardTabsProps) {
  const searchParams = useSearchParams();
  const router = useRouter();
  const pathname = usePathname();

  const activeTab = searchParams.get("tab") === "table" ? "table" : "kanban";

  function onTabChange(nextTab: string) {
    if (nextTab === "kanban") {
      const kanbanQs = new URLSearchParams(searchParams.toString());
      kanbanQs.delete("tab");
      router.replace(`${pathname}?${kanbanQs.toString()}`, { scroll: false });
      return;
    }

    const tableQs = new URLSearchParams(searchParams.toString());
    tableQs.set("tab", "table");
    tableQs.set("page", "1");
    tableQs.set("size", "10");
    router.replace(`${pathname}?${tableQs.toString()}`, { scroll: false });
  }

  return (
    <Tabs value={activeTab} onValueChange={onTabChange} className="gap-3">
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
