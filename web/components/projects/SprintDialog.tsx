"use client";

import { useEffect, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { endOfDay, format, startOfDay } from "date-fns";
import { CalendarIcon, Loader2 } from "lucide-react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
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
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";
import type { SprintResponse } from "@/lib/api/generated";
import {
  createSprintMutation,
  getProjectSprintsQueryKey,
  getProjectTicketListQueryKey,
  getProjectTicketsQueryKey,
  updateSprintMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { cn } from "@/lib/utils";

const SPRINT_STATUSES = ["planned", "active", "completed"] as const;

const SPRINT_STATUS_LABELS: Record<SprintResponse["status"], string> = {
  planned: "Planned",
  active: "Active",
  completed: "Completed",
};

const sprintFormSchema = z
  .object({
    title: z
      .string()
      .trim()
      .min(1, "Sprint title is required.")
      .max(255, "Sprint title must not exceed 255 characters."),
    description: z.string(),
    status: z.enum(SPRINT_STATUSES, {
      required_error: "Please select a sprint status.",
    }),
    startDate: z.date({ required_error: "Start date is required." }),
    endDate: z.date({ required_error: "End date is required." }),
  })
  .refine(
    (values) =>
      endOfDay(values.endDate).getTime() >
      startOfDay(values.startDate).getTime(),
    {
      path: ["endDate"],
      message: "End date must be on or after start date.",
    },
  );

type SprintFormValues = z.infer<typeof sprintFormSchema>;

interface SprintDialogProps {
  codePrefix: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  sprint: SprintResponse | null;
  hasActiveSprint: boolean;
}

export default function SprintDialog({
  codePrefix,
  open,
  onOpenChange,
  sprint,
  hasActiveSprint,
}: SprintDialogProps) {
  const queryClient = useQueryClient();
  const isEditing = sprint !== null;
  const [startDateOpen, setStartDateOpen] = useState(false);
  const [endDateOpen, setEndDateOpen] = useState(false);

  const form = useForm<SprintFormValues>({
    resolver: zodResolver(sprintFormSchema),
    defaultValues: {
      title: "",
      description: "",
      status: "planned",
    },
  });

  useEffect(() => {
    if (!open) return;
    if (sprint) {
      form.reset({
        title: sprint.title,
        description: sprint.description ?? "",
        status: sprint.status,
        startDate: new Date(sprint.startDate),
        endDate: new Date(sprint.endDate),
      });
    } else {
      form.reset({
        title: "",
        description: "",
        status: hasActiveSprint ? "planned" : "active",
        startDate: undefined,
        endDate: undefined,
      });
    }
    setStartDateOpen(false);
    setEndDateOpen(false);
  }, [open, sprint, hasActiveSprint, form]);

  const invalidateSprints = () =>
    Promise.all([
      queryClient.invalidateQueries({
        queryKey: getProjectSprintsQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      }),
      queryClient.invalidateQueries({
        queryKey: getProjectTicketsQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      }),
      queryClient.invalidateQueries({
        queryKey: getProjectTicketListQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      }),
    ]);

  const createMutate = useMutation({
    ...createSprintMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await invalidateSprints();
      toast.success(res?.message ?? "Sprint created.");
      onOpenChange(false);
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to create sprint.",
      );
    },
  });

  const updateMutate = useMutation({
    ...updateSprintMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await invalidateSprints();
      toast.success(res?.message ?? "Sprint updated.");
      onOpenChange(false);
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to update sprint.",
      );
    },
  });

  const isPending = createMutate.isPending || updateMutate.isPending;

  function handleOpenChange(nextOpen: boolean) {
    if (isPending) return;
    onOpenChange(nextOpen);
  }

  function onSubmit(values: SprintFormValues) {
    const body = {
      title: values.title.trim(),
      description: values.description.trim(),
      status: values.status,
      startDate: startOfDay(values.startDate).toISOString(),
      endDate: endOfDay(values.endDate).toISOString(),
    };

    if (isEditing && sprint) {
      updateMutate.mutate({
        path: { codePrefix, sprintId: sprint.id },
        body,
      });
      return;
    }

    createMutate.mutate({
      path: { codePrefix },
      body,
    });
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent className="sm:max-w-[520px]">
        <DialogHeader>
          <DialogTitle>
            {isEditing ? "Edit Sprint" : "Create Sprint"}
          </DialogTitle>
          <DialogDescription>
            {isEditing
              ? "Update sprint details, schedule, or status."
              : "Plan a new sprint period for this project."}
          </DialogDescription>
        </DialogHeader>

        <Form {...form}>
          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4">
            <FormField
              control={form.control}
              name="title"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Title</FormLabel>
                  <FormControl>
                    <Input
                      placeholder="e.g. Sprint 1 - Core Ticketing"
                      disabled={isPending}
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
                      placeholder="Optional sprint goal or notes"
                      className="min-h-[88px] resize-none"
                      disabled={isPending}
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <FormField
              control={form.control}
              name="status"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Status</FormLabel>
                  <Select
                    onValueChange={field.onChange}
                    value={field.value}
                    disabled={isPending}
                  >
                    <FormControl>
                      <SelectTrigger>
                        <SelectValue placeholder="Select status" />
                      </SelectTrigger>
                    </FormControl>
                    <SelectContent>
                      {SPRINT_STATUSES.map((statusOption) => (
                        <SelectItem key={statusOption} value={statusOption}>
                          {SPRINT_STATUS_LABELS[statusOption]}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FormMessage />
                </FormItem>
              )}
            />

            <div className="grid gap-4 sm:grid-cols-2">
              <FormField
                control={form.control}
                name="startDate"
                render={({ field }) => (
                  <FormItem className="flex flex-col">
                    <FormLabel>Start Date</FormLabel>
                    <Popover
                      open={startDateOpen}
                      onOpenChange={setStartDateOpen}
                    >
                      <PopoverTrigger asChild>
                        <FormControl>
                          <Button
                            type="button"
                            variant="outline"
                            disabled={isPending}
                            className={cn(
                              "justify-start text-left font-normal",
                              !field.value && "text-muted-foreground",
                            )}
                          >
                            <CalendarIcon className="mr-2 h-4 w-4" />
                            {field.value
                              ? format(field.value, "dd MMM yyyy")
                              : "Pick start date"}
                          </Button>
                        </FormControl>
                      </PopoverTrigger>
                      <PopoverContent className="w-auto p-0" align="start">
                        <Calendar
                          mode="single"
                          selected={field.value}
                          onSelect={(date) => {
                            field.onChange(date);
                            setStartDateOpen(false);
                          }}
                          initialFocus
                        />
                      </PopoverContent>
                    </Popover>
                    <FormMessage />
                  </FormItem>
                )}
              />

              <FormField
                control={form.control}
                name="endDate"
                render={({ field }) => (
                  <FormItem className="flex flex-col">
                    <FormLabel>End Date</FormLabel>
                    <Popover open={endDateOpen} onOpenChange={setEndDateOpen}>
                      <PopoverTrigger asChild>
                        <FormControl>
                          <Button
                            type="button"
                            variant="outline"
                            disabled={isPending}
                            className={cn(
                              "justify-start text-left font-normal",
                              !field.value && "text-muted-foreground",
                            )}
                          >
                            <CalendarIcon className="mr-2 h-4 w-4" />
                            {field.value
                              ? format(field.value, "dd MMM yyyy")
                              : "Pick end date"}
                          </Button>
                        </FormControl>
                      </PopoverTrigger>
                      <PopoverContent className="w-auto p-0" align="start">
                        <Calendar
                          mode="single"
                          selected={field.value}
                          onSelect={(date) => {
                            field.onChange(date);
                            setEndDateOpen(false);
                          }}
                          initialFocus
                        />
                      </PopoverContent>
                    </Popover>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>

            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                disabled={isPending}
                onClick={() => handleOpenChange(false)}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={isPending}>
                {isPending ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Saving...
                  </>
                ) : isEditing ? (
                  "Save Changes"
                ) : (
                  "Create Sprint"
                )}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
