"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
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
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import DeleteProjectDialog from "./DeleteProjectDialog";
import { PROJECT_STATUSES } from "@/lib/ticket-status";
import { CURRENT_PROJECT_KEY, CURRENT_ROLE } from "@/lib/mock-session";
import type { ProjectAggregateResponse } from "@/lib/api/generated";
import { useMemo } from "react";

type ProjectStatus = ProjectAggregateResponse["projectStatus"];

const projectFormSchema = z.object({
  name: z
    .string()
    .min(3, { message: "Project name must be at least 3 characters" }),
  description: z
    .string()
    .min(10, { message: "Description must be at least 10 characters" }),
  status: z.enum(PROJECT_STATUSES),
});

type ProjectFormValues = z.infer<typeof projectFormSchema>;

export default function ProjectDetailForm() {
  const projectStatusList = useMemo(() => {
    const list: ProjectStatus[] = ["on_going", "on_hold", "done", "teminated"];
  }, []);

  const form = useForm<ProjectFormValues>({
    resolver: zodResolver(projectFormSchema),
    defaultValues: {
      name: "",
      description: "",
      status: "ACTIVE",
    },
  });
  const isMaintainer = CURRENT_ROLE === "MAINTAINER";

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
                    <Select
                      onValueChange={field.onChange}
                      defaultValue={field.value}
                    >
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Select status" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>[projectStatusList.map()]</SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>
          </CardContent>
          <CardFooter className="flex justify-between space-x-2 mt-10">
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
          </CardFooter>
        </form>
      </Form>
    </Card>
  );
}
