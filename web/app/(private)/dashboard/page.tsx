"use client";

import { useCallback, useEffect, useState } from "react";
import { toast } from "sonner";
import { ProjectDialog, ProjectMapper } from "@/components/dashboard";
import { apiClient } from "@/lib/api/client";
import {
  getProjectList,
  type ApiResponseVoid,
  type ProjectAggregateResponse,
} from "@/lib/api/generated";

export default function DashboardPage() {
  const [projects, setProjects] = useState<ProjectAggregateResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);

  const fetchProjects = useCallback(async () => {
    try {
      const { data, error } = await getProjectList({ client: apiClient });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to load projects");
        return;
      }

      setProjects(data?.data ?? []);
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchProjects();
  }, [fetchProjects]);

  return (
    <div className="px-4 md:px-6 lg:px-12 py-6">
      <div className="flex justify-between items-center">
        <h1 className="text-3xl font-semibold">Dashboard</h1>
        <ProjectDialog onSuccess={fetchProjects} />
      </div>
      <ProjectMapper projects={projects} isLoading={isLoading} />
    </div>
  );
}
