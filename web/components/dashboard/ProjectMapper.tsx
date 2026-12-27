"use client";

import { useState } from "react";
import { ChevronLeft, ChevronRight, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { ProjectAggregateResponse } from "@/lib/api/generated";
import ProjectCard from "./ProjectCard";

const PROJECTS_PER_PAGE = 8;

interface ProjectMapperProps {
  projects: ProjectAggregateResponse[];
  isLoading: boolean;
}

export default function ProjectMapper({
  projects,
  isLoading,
}: ProjectMapperProps) {
  const [page, setPage] = useState(0);

  if (isLoading) {
    return (
      <div className="flex justify-center py-12">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  if (projects.length === 0) {
    return (
      <p className="mt-4 text-sm text-muted-foreground">
        No projects yet. Create your first project to get started.
      </p>
    );
  }

  const totalPages = Math.max(1, Math.ceil(projects.length / PROJECTS_PER_PAGE));
  const currentPage = Math.min(page, totalPages - 1);
  const startIndex = currentPage * PROJECTS_PER_PAGE;
  const visibleProjects = projects.slice(
    startIndex,
    startIndex + PROJECTS_PER_PAGE,
  );
  const rangeStart = startIndex + 1;
  const rangeEnd = startIndex + visibleProjects.length;

  return (
    <div>
      <div className="grid gap-4 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-4 mt-4">
        {visibleProjects.map((project) => (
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

      {projects.length > PROJECTS_PER_PAGE && (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-3 text-sm text-muted-foreground">
          <span>
            Showing {rangeStart}–{rangeEnd} of {projects.length} projects
          </span>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={currentPage === 0}
              onClick={() => setPage((prev) => Math.max(0, prev - 1))}
            >
              <ChevronLeft className="h-4 w-4" />
              Previous
            </Button>
            <span className="px-1 text-xs">
              Page {currentPage + 1} of {totalPages}
            </span>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={currentPage >= totalPages - 1}
              onClick={() =>
                setPage((prev) => Math.min(totalPages - 1, prev + 1))
              }
            >
              Next
              <ChevronRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}
