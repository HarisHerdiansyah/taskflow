import Link from "next/link";
import { Settings } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ProjectBoardTabs, TicketDialog } from "@/components/projects";

export default async function ProjectsPage({
  params,
}: {
  params: Promise<{ projectId: string }>;
}) {
  const { projectId } = await params;
  return (
    <>
      <div className="px-4 md:px-6 lg:px-12 pt-5 pb-3 flex flex-wrap justify-between items-center gap-3">
        <h1 className="text-2xl font-semibold">Project Board</h1>
        <div className="flex gap-2">
          <Button variant="outline" size="sm" asChild>
            <Link href={`/projects/${projectId}/detail`}>
              <Settings />
              Project Settings
            </Link>
          </Button>
          <TicketDialog codePrefix={projectId} />
        </div>
      </div>
      <ProjectBoardTabs codePrefix={projectId} />
    </>
  );
}
