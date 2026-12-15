import { Loader2 } from "lucide-react";
import type { ProjectAggregateResponse } from "@/lib/api/generated";
import ProjectCard from "./ProjectCard";

interface ProjectMapperProps {
  projects: ProjectAggregateResponse[];
  isLoading: boolean;
}

export default function ProjectMapper({
  projects,
  isLoading,
}: ProjectMapperProps) {
  if (isLoading) {
    return (
      <div className="flex justify-center py-12">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  if (projects.length === 0) {
    return (
      <p className="mt-6 text-sm text-muted-foreground">
        No projects yet. Create your first project to get started.
      </p>
    );
  }

  return (
    <div className="grid gap-6 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-4 mt-6">
      {projects.map((project) => (
        <ProjectCard
          key={project.codePrefix}
          codePrefix={project.codePrefix}
          title={project.projectName}
          description={project.description}
          totalTickets={project.totalTicket ?? 0}
          totalMembers={project.totalMember ?? 0}
          status={project.projectStatus}
        />
      ))}
    </div>
  );
}
