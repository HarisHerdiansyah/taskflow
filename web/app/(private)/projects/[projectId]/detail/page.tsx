import Link from "next/link";
import { ChevronLeft } from "lucide-react";
import {
  ProjectDetailForm,
  ProjectMember,
  ProjectSprints,
  ProjectWorkflow,
} from "@/components/projects";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";

export default async function ProjectDetail({
  params,
}: {
  params: Promise<{ projectId: string }>;
}) {
  const codePrefix = (await params).projectId;

  return (
    <div className="px-4 md:px-6 lg:px-12 py-6">
      <Link
        href={`/projects/${codePrefix}`}
        className="inline-flex items-center gap-2 mb-3 text-muted-foreground hover:underline"
      >
        <ChevronLeft className="h-5 w-5" />
        <span>Back to Board</span>
      </Link>
      <h1 className="text-3xl font-semibold">Project Detail</h1>
      <Tabs defaultValue="information" className="my-8">
        <TabsList>
          <TabsTrigger value="information">Information</TabsTrigger>
          <TabsTrigger value="member">Member</TabsTrigger>
          <TabsTrigger value="workflow">Workflow</TabsTrigger>
        </TabsList>
        <TabsContent value="information">
          <ProjectDetailForm codePrefix={codePrefix} />
        </TabsContent>
        <TabsContent value="member">
          <ProjectMember codePrefix={codePrefix} />
        </TabsContent>
        <TabsContent value="workflow" className="space-y-6">
          <ProjectWorkflow codePrefix={codePrefix} />
          <ProjectSprints codePrefix={codePrefix} />
        </TabsContent>
      </Tabs>
    </div>
  );
}
