"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Loader2, Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import {
  Form,
  FormControl,
  FormDescription,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { toast } from "sonner";
import { zNewProjectRequest } from "@/lib/api/generated/zod.gen";
import { apiClient } from "@/lib/api/client";
import {
  createProjectMutation,
  getProjectListQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { handleApiFormError } from "@/lib/api/errors";

const projectFormSchema = zNewProjectRequest.extend({
  name: z
    .string()
    .trim()
    .min(1, { message: "Project name is required" })
    .max(255),
  codePrefix: z
    .string()
    .trim()
    .min(1, { message: "Project ticket prefix is required" })
    .max(20),
  description: z.string().trim().min(1, { message: "Description is required" }),
});

type ProjectFormValues = z.infer<typeof projectFormSchema>;

interface ProjectDialogProps {
  onSuccess?: () => void | Promise<void>;
}

export default function ProjectDialog({ onSuccess }: ProjectDialogProps) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();

  const form = useForm<ProjectFormValues>({
    resolver: zodResolver(projectFormSchema),
    defaultValues: { name: "", codePrefix: "", description: "" },
  });

  const createMutate = useMutation({
    ...createProjectMutation({ client: apiClient }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({
        queryKey: getProjectListQueryKey({ client: apiClient }),
      });
      toast.success("Project created!");
      await onSuccess?.();
      form.reset();
      setOpen(false);
    },
    onError: (error, variables) => {
      handleApiFormError(
        error,
        variables.body,
        form.setError,
        "Create project failed",
      );
    },
  });

  function onSubmit(data: ProjectFormValues) {
    createMutate.mutate({ body: data });
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button className="cursor-pointer">
          <Plus />
          Create Project
        </Button>
      </DialogTrigger>
      <DialogContent className="sm:max-w-[600px]">
        <DialogHeader>
          <DialogTitle>Create New Project</DialogTitle>
          <DialogDescription>
            You will automatically become the administrator of this project.
          </DialogDescription>
        </DialogHeader>
        <Form {...form}>
          <form
            onSubmit={form.handleSubmit(onSubmit)}
            className="space-y-6 py-4"
          >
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
              name="codePrefix"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Project Ticket Prefix</FormLabel>
                  <FormControl>
                    <Input
                      placeholder="MEP"
                      maxLength={5}
                      {...field}
                      onChange={(e) =>
                        field.onChange(e.target.value.toUpperCase())
                      }
                    />
                  </FormControl>
                  <FormDescription>
                    Ticket code prefix, e.g. MEP-101.
                  </FormDescription>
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
                      placeholder="Describe the project"
                      className="min-h-[100px]"
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                onClick={() => setOpen(false)}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={createMutate.isPending}>
                {createMutate.isPending ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Creating...
                  </>
                ) : (
                  "Create Project"
                )}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
