"use client";

import { useEffect, useMemo } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import type {
  ApiResponseVoid,
  ProjectAggregateResponse,
} from "@/lib/api/generated";
import { zProjectInfoResponse } from "@/lib/api/generated/zod.gen";
import { apiClient } from "@/lib/api/client";
import { getProjectInfo } from "@/lib/api/generated";
import { toast } from "sonner";

type ProjectStatus = ProjectAggregateResponse["projectStatus"];
type ProjectFormValues = z.infer<typeof zProjectInfoResponse>;

interface ProjectDetailFormProps {
  codePrefix: string;
}

export default function ProjectDetailForm({
  codePrefix,
}: ProjectDetailFormProps) {
  const projectStatusList = useMemo(() => {
    const list: ProjectStatus[] = ["on_going", "on_hold", "done", "terminated"];
    return list;
  }, []);

  const form = useForm<ProjectFormValues>({
    resolver: zodResolver(zProjectInfoResponse),
    defaultValues: {
      name: "",
      description: "",
      status: "on_going",
    },
  });

  useEffect(() => {
    let active = true;

    async function fetchProjectInfo() {
      try {
        const { data, error } = await getProjectInfo({
          client: apiClient,
          path: { codePrefix },
        });

        if (!active) return;
        if (error) {
          const apiError = error as Partial<ApiResponseVoid> | undefined;
          toast.error(apiError?.message ?? "Failed to fetch project info.");
          return;
        }

        if (data?.data) {
          form.reset(data.data);
        }
      } catch {
        if (active) {
          toast.error("Unable to reach server. Please try again.");
        }
      }
    }

    void fetchProjectInfo();

    return () => {
      active = false;
    };
  }, [codePrefix, form]);

  return (
    <Card>
      <CardHeader>
        <CardTitle>Project Information</CardTitle>
      </CardHeader>
      <Form {...form}>
        <form>
          <CardContent className="space-y-6">
            <FormField
              control={form.control}
              name="name"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Project Name</FormLabel>
                  <FormControl>
                    <Input placeholder="Enter project name" {...field} />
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
                    <Select onValueChange={field.onChange} value={field.value}>
                      <FormControl>
                        <SelectTrigger className="capitalize">
                          <SelectValue placeholder="Select status" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent className="capitlatize">
                        {projectStatusList.map((e) => (
                          <SelectItem value={e} key={e} className="capitalize">
                            {e.replace("_", " ")}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>
          </CardContent>
          {/* PR nanti buat dapetin user role di sebuah proyek */}
          {/* <CardFooter className="flex justify-between space-x-2 mt-10">
            {isMaintainer ? (
              <DeleteProjectDialog projectKey={CURRENT_PROJECT_KEY} />
            ) : (
              <span className="text-sm text-muted-foreground">
                Only MAINTAINERs can update project settings.
              </span>
            )}
            <div className="flex space-x-2">
              <Button
                variant="outline"
                type="button"
                onClick={() => form.reset()}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={!isMaintainer}>
                Save Changes
              </Button>
            </div>
          </CardFooter> */}
        </form>
      </Form>
    </Card>
  );
}
