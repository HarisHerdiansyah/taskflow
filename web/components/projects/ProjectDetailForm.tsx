"use client";

import { useEffect, useMemo } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { Archive, ArchiveRestore, Loader2 } from "lucide-react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage, handleApiFormError } from "@/lib/api/errors";
import type { ProjectInfoResponse } from "@/lib/api/generated";
import {
  getMyActiveTicketsQueryKey,
  getProjectInfoQueryKey,
  getProjectListQueryKey,
  getProjectMembersOptions,
  unarchiveProjectMutation,
  updateProjectMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { projectInfoQueryOptions } from "./queries";
import DeleteProjectDialog from "./DeleteProjectDialog";

type ProjectStatus = ProjectInfoResponse["status"];

const projectFormSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Project name is required")
    .max(255, "Project name must not exceed 255 characters"),
  description: z.string().trim().min(1, "Description is required"),
  status: z.enum(["on_going", "on_hold", "done", "archived"]),
});

type ProjectFormValues = z.infer<typeof projectFormSchema>;

interface ProjectDetailFormProps {
  codePrefix: string;
}

export default function ProjectDetailForm({
  codePrefix,
}: ProjectDetailFormProps) {
  const queryClient = useQueryClient();

  const projectStatusList = useMemo<ProjectStatus[]>(
    () => ["on_going", "on_hold", "done"],
    [],
  );

  const infoQuery = useQuery(projectInfoQueryOptions(codePrefix));
  const membersQuery = useQuery(
    getProjectMembersOptions({ client: apiClient, path: { codePrefix } }),
  );

  const savedInfo = infoQuery.data?.data ?? null;
  const members = membersQuery.data?.data ?? [];

  const currentUser = getCurrentUser();
  const me = members.find((m) => m.email === currentUser?.email);
  const isMaintainer = me?.role === "admin" || me?.role === "maintainer";
  const isArchived = savedInfo?.status === "archived";

  const form = useForm<ProjectFormValues>({
    resolver: zodResolver(projectFormSchema),
    defaultValues: {
      name: "",
      description: "",
      status: "on_going",
    },
  });

  useEffect(() => {
    if (savedInfo) {
      form.reset(savedInfo);
    }
  }, [savedInfo, form]);

  useEffect(() => {
    if (infoQuery.isError) {
      toast.error(
        getApiErrorMessage(infoQuery.error, "Failed to fetch project info."),
      );
    }
  }, [infoQuery.isError, infoQuery.error]);

  const invalidateProjectQueries = () =>
    Promise.all([
      queryClient.invalidateQueries({
        queryKey: getProjectInfoQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      }),
      queryClient.invalidateQueries({
        queryKey: getProjectListQueryKey({ client: apiClient }),
      }),
      queryClient.invalidateQueries({
        queryKey: getMyActiveTicketsQueryKey({ client: apiClient }),
      }),
    ]);

  const updateMutate = useMutation({
    ...updateProjectMutation({ client: apiClient }),
    onSuccess: async (data) => {
      if (data?.data) {
        form.reset(data.data);
      }
      await invalidateProjectQueries();
      toast.success(data?.message ?? "Project information updated.");
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to update project.",
      );
    },
  });

  const unarchiveMutate = useMutation({
    ...unarchiveProjectMutation({ client: apiClient }),
    onSuccess: async (data) => {
      if (data?.data) {
        form.reset(data.data);
      }
      await invalidateProjectQueries();
      toast.success(data?.message ?? "Project has been unarchived.");
    },
    onError: (error) => {
      toast.error(getApiErrorMessage(error, "Failed to unarchive project."));
    },
  });

  function onSubmit(values: ProjectFormValues) {
    if (!isMaintainer || isArchived || values.status === "archived") return;

    updateMutate.mutate({
      path: { codePrefix },
      body: {
        name: values.name.trim(),
        description: values.description.trim(),
        status: values.status,
      },
    });
  }

  function handleUnarchive() {
    if (!isMaintainer || !isArchived || unarchiveMutate.isPending) return;
    unarchiveMutate.mutate({ path: { codePrefix } });
  }

  const inputsDisabled =
    !isMaintainer ||
    isArchived ||
    updateMutate.isPending ||
    infoQuery.isPending;

  return (
    <Card>
      <CardHeader>
        <CardTitle>Project Information</CardTitle>
      </CardHeader>
      <Form {...form}>
        <form onSubmit={form.handleSubmit(onSubmit)}>
          <CardContent className="space-y-6">
            {isArchived && (
              <div className="flex items-center gap-2 rounded-md border border-slate-300 bg-slate-100 px-3 py-2 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300">
                <Archive className="h-4 w-4 shrink-0" />
                <span>
                  This project is archived and currently in read-only mode.
                </span>
              </div>
            )}

            <FormField
              control={form.control}
              name="name"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Project Name</FormLabel>
                  <FormControl>
                    <Input
                      placeholder="Enter project name"
                      disabled={inputsDisabled}
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <FormField
              control={form.control}
              name="description"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Description</FormLabel>
                  <FormControl>
                    <Textarea
                      placeholder="Enter project description"
                      className="min-h-[120px] resize-none"
                      disabled={inputsDisabled}
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <div className="grid gap-6 md:grid-cols-2">
              <FormField
                control={form.control}
                name="status"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Status</FormLabel>
                    <Select
                      onValueChange={field.onChange}
                      value={field.value}
                      disabled={inputsDisabled}
                    >
                      <FormControl>
                        <SelectTrigger className="capitalize">
                          <SelectValue placeholder="Select status" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent className="capitalize">
                        {projectStatusList.map((e) => (
                          <SelectItem value={e} key={e} className="capitalize">
                            {e.replace("_", " ")}
                          </SelectItem>
                        ))}
                        {field.value === "archived" && (
                          <SelectItem value="archived" className="capitalize">
                            archived
                          </SelectItem>
                        )}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>
          </CardContent>

          <CardFooter className="flex flex-wrap justify-between gap-3 mt-10">
            <div>
              {isMaintainer ? (
                isArchived ? (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={unarchiveMutate.isPending}
                    onClick={handleUnarchive}
                  >
                    {unarchiveMutate.isPending ? (
                      <>
                        <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                        Unarchiving...
                      </>
                    ) : (
                      <>
                        <ArchiveRestore />
                        Unarchive Project
                      </>
                    )}
                  </Button>
                ) : (
                  <DeleteProjectDialog projectKey={codePrefix} />
                )
              ) : (
                <span className="text-sm text-muted-foreground">
                  Only project admins can update or archive project settings.
                </span>
              )}
            </div>
            <div className="flex space-x-2">
              <Button
                variant="outline"
                type="button"
                disabled={inputsDisabled || !form.formState.isDirty}
                onClick={() => savedInfo && form.reset(savedInfo)}
              >
                Cancel
              </Button>
              <Button
                type="submit"
                disabled={inputsDisabled || !form.formState.isDirty}
              >
                {updateMutate.isPending ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Saving...
                  </>
                ) : (
                  "Save Changes"
                )}
              </Button>
            </div>
          </CardFooter>
        </form>
      </Form>
    </Card>
  );
}
