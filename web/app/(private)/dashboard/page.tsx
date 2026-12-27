"use client";

import { useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { toast } from "sonner";
import {
  MyActiveTicketsTable,
  ProjectDialog,
  ProjectMapper,
} from "@/components/dashboard";
import { Separator } from "@/components/ui/separator";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import { getProjectListOptions } from "@/lib/api/generated/@tanstack/react-query.gen";

export default function DashboardPage() {
  const { data, isPending, isError, error } = useQuery(
    getProjectListOptions({ client: apiClient }),
  );

  useEffect(() => {
    if (isError) {
      toast.error(getApiErrorMessage(error, "Failed to load projects"));
    }
  }, [isError, error]);

  return (
    <div className="px-4 md:px-6 lg:px-12 py-6">
      <div className="flex justify-between items-center">
        <h1 className="text-3xl font-semibold">Dashboard</h1>
        <ProjectDialog />
      </div>
      <ProjectMapper projects={data?.data ?? []} isLoading={isPending} />
      <Separator className="my-8" />
      <MyActiveTicketsTable />
    </div>
  );
}
