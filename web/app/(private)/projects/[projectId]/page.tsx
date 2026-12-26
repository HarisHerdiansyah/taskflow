import Link from "next/link";
import { Settings } from "lucide-react";
import { Button } from "@/components/ui/button";
import { KanbanBoard, TicketDialog } from "@/components/projects";

export default async function ProjectsPage({
  params,
}: {
  params: Promise<{ projectId: string }>;
}) {
  const { projectId } = await params;
  return (
    <>
      <div className="px-4 md:px-6 lg:px-12 py-6 flex justify-between items-center">
        <h1 className="text-3xl font-semibold">Project Board</h1>
        <div className="flex gap-2">
          <Button variant="outline" asChild>
            <Link href={`/projects/${projectId}/detail`}>
              <Settings />
              Project Settings
            </Link>
          </Button>
          <TicketDialog codePrefix={projectId} />
        </div>
      </div>
      <KanbanBoard codePrefix={projectId} />
    </>
  );
}
