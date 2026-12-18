"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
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
import {
  getProjectInfo,
  getProjectMembers,
  unarchiveProject,
  updateProject,
  type ApiResponseVoid,
  type ProjectInfoResponse,
  type ProjectMemberResponse,
} from "@/lib/api/generated";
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
  const [members, setMembers] = useState<ProjectMemberResponse[]>([]);
  const [savedInfo, setSavedInfo] = useState<ProjectFormValues | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isUnarchiving, setIsUnarchiving] = useState(false);

  const projectStatusList = useMemo<ProjectStatus[]>(
    () => ["on_going", "on_hold", "done"],
    [],
  );

  const currentUser = getCurrentUser();
  const me = members.find((m) => m.email === currentUser?.email);
  const isAdmin = me?.role === "admin";
  const isArchived = savedInfo?.status === "archived";

  const form = useForm<ProjectFormValues>({
    resolver: zodResolver(projectFormSchema),
    defaultValues: {
      name: "",
      description: "",
      status: "on_going",
    },
  });

  const fetchProjectData = useCallback(async () => {
    try {
      const [infoRes, membersRes] = await Promise.all([
        getProjectInfo({ client: apiClient, path: { codePrefix } }),
        getProjectMembers({ client: apiClient, path: { codePrefix } }),
      ]);

      if (infoRes.error) {
        const apiError = infoRes.error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to fetch project info.");
      } else if (infoRes.data?.data) {
        setSavedInfo(infoRes.data.data);
        form.reset(infoRes.data.data);
      }

      if (!membersRes.error && membersRes.data?.data) {
        setMembers(membersRes.data.data);
      }
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsLoading(false);
    }
  }, [codePrefix, form]);

  useEffect(() => {
    void fetchProjectData();
  }, [fetchProjectData]);

  async function onSubmit(values: ProjectFormValues) {
    if (!isAdmin || isArchived || values.status === "archived") return;

    setIsSubmitting(true);
    try {
      const { data, error } = await updateProject({
        client: apiClient,
        path: { codePrefix },
        body: {
          name: values.name.trim(),
          description: values.description.trim(),
          status: values.status,
        },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to update project.");
        return;
      }

      if (data?.data) {
        setSavedInfo(data.data);
        form.reset(data.data);
      }
      toast.success(data?.message ?? "Project information updated.");
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleUnarchive() {
    if (!isAdmin || !isArchived || isUnarchiving) return;

    setIsUnarchiving(true);
    try {
      const { data, error } = await unarchiveProject({
        client: apiClient,
        path: { codePrefix },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to unarchive project.");
        return;
      }

      toast.success(data?.message ?? "Project has been unarchived.");
      await fetchProjectData();
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsUnarchiving(false);
    }
  }

  const inputsDisabled = !isAdmin || isArchived || isSubmitting || isLoading;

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
              {isAdmin ? (
                isArchived ? (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={isUnarchiving}
                    onClick={() => void handleUnarchive()}
                  >
                    {isUnarchiving ? (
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
                  <DeleteProjectDialog
                    projectKey={codePrefix}
                    onArchived={fetchProjectData}
                  />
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
                {isSubmitting ? (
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
