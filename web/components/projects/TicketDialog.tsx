"use client";

import { useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { endOfDay, format } from "date-fns";
import {
  CalendarIcon,
  Loader2,
  Plus,
} from "lucide-react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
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
import { RichTextEditor } from "@/components/ui/rich-text-editor";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  createTicketMutation,
  getMyActiveTicketsQueryKey,
  getProjectListQueryKey,
  getProjectMembersOptions,
  getProjectSprintsOptions,
  getProjectTicketListQueryKey,
  getProjectTicketsQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";
import { PRIORITY_META, PRIORITY_OPTIONS } from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";
import { toast } from "sonner";
import { projectInfoQueryOptions } from "./queries";

const BACKLOG_SPRINT_VALUE = "__backlog__";

const ticketFormSchema = z.object({
  title: z
    .string()
    .trim()
    .min(1, { message: "Title is required" })
    .max(255, { message: "Title must not exceed 255 characters" }),
  description: z.string().trim().min(1, { message: "Description is required" }),
  assigneeId: z.string().min(1, { message: "Please select an assignee" }),
  sprintId: z.string(),
  priority: z.enum(PRIORITY_OPTIONS, {
    required_error: "Please select a priority level",
  }),
  dueDate: z.date({ required_error: "Please select a due date" }),
});

type TicketFormValues = z.infer<typeof ticketFormSchema>;

interface TicketDialogProps {
  codePrefix: string;
}

export default function TicketDialog({ codePrefix }: TicketDialogProps) {
  const [open, setOpen] = useState(false);
  const [dueDateOpen, setDueDateOpen] = useState(false);
  const queryClient = useQueryClient();

  const { data: projectInfoRes } = useQuery(
    projectInfoQueryOptions(codePrefix),
  );
  const isArchived = projectInfoRes?.data?.status === "archived";

  const { data: membersRes } = useQuery({
    ...getProjectMembersOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    enabled: open,
    staleTime: 5 * 60 * 1000,
  });
  const members = membersRes?.data ?? [];

  const { data: sprintsRes } = useQuery({
    ...getProjectSprintsOptions({
      client: apiClient,
      path: { codePrefix },
    }),
    enabled: open,
    staleTime: 5 * 60 * 1000,
  });
  const assignableSprints = (sprintsRes?.data ?? []).filter(
    (s) => s.status === "active" || s.status === "planned",
  );

  const form = useForm<TicketFormValues>({
    resolver: zodResolver(ticketFormSchema),
    defaultValues: {
      title: "",
      description: "",
      assigneeId: "",
      sprintId: BACKLOG_SPRINT_VALUE,
      priority: "medium",
    },
  });

  const createTicketMutate = useMutation({
    ...createTicketMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await Promise.all([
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
        queryClient.invalidateQueries({
          queryKey: getProjectListQueryKey({ client: apiClient }),
        }),
        queryClient.invalidateQueries({
          queryKey: getMyActiveTicketsQueryKey({ client: apiClient }),
        }),
      ]);
      setOpen(false);
      setDueDateOpen(false);
      toast.success(data.message ?? "Ticket created.");
      form.reset();
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to create ticket. Try again later.",
      );
    },
  });

  const isSubmitting = createTicketMutate.isPending;

  function handleOpenChange(nextOpen: boolean) {
    if (isSubmitting) return;
    if (!nextOpen) {
      form.reset();
      setDueDateOpen(false);
    }
    setOpen(nextOpen);
  }

  function onSubmit(values: TicketFormValues) {
    if (isArchived || isSubmitting) return;
    createTicketMutate.mutate({
      path: { codePrefix },
      body: {
        title: values.title,
        description: values.description,
        assigneeId: values.assigneeId,
        sprintId:
          values.sprintId === BACKLOG_SPRINT_VALUE
            ? undefined
            : values.sprintId,
        priority: values.priority,
        dueDate: endOfDay(values.dueDate).toISOString(),
      },
    });
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger asChild>
        <Button
          size="sm"
          disabled={isArchived}
          title={isArchived ? "Archived projects are read-only" : undefined}
        >
          <Plus />
          Create Issue
        </Button>
      </DialogTrigger>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>Create New Ticket</DialogTitle>
          <DialogDescription>
            Fill in the details below to create a new ticket.
          </DialogDescription>
        </DialogHeader>
        <Form {...form}>
          <form
            onSubmit={form.handleSubmit(onSubmit)}
            className="space-y-6 py-4"
          >
            {/* Title */}
            <FormField
              control={form.control}
              name="title"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-center gap-4">
                  <FormLabel className="text-right">Title</FormLabel>
                  <div className="col-span-3">
                    <FormControl>
                      <Input placeholder="Enter ticket title" {...field} />
                    </FormControl>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            {/* Description */}
            <FormField
              control={form.control}
              name="description"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-start gap-4">
                  <FormLabel className="text-right pt-2">Description</FormLabel>
                  <div className="col-span-3">
                    <FormControl>
                      <RichTextEditor
                        placeholder="Describe the ticket in detail"
                        value={field.value}
                        onChange={field.onChange}
                        onBlur={field.onBlur}
                      />
                    </FormControl>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            {/* Assignee */}
            <FormField
              control={form.control}
              name="assigneeId"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-center gap-4">
                  <FormLabel className="text-right">Assignee</FormLabel>
                  <div className="col-span-3">
                    <Select onValueChange={field.onChange} value={field.value}>
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Select team member" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        {members.map((member) => (
                          <SelectItem
                            key={member.userId}
                            value={member.userId}
                            className="flex items-center gap-2"
                          >
                            <div className="flex items-center gap-2">
                              <Avatar className="h-6 w-6">
                                <AvatarFallback>
                                  {member.userName.charAt(0).toUpperCase()}
                                </AvatarFallback>
                              </Avatar>
                              <span className="capitalize">
                                {member.userName}
                              </span>
                            </div>
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            {/* Sprint */}
            <FormField
              control={form.control}
              name="sprintId"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-center gap-4">
                  <FormLabel className="text-right">Sprint</FormLabel>
                  <div className="col-span-3">
                    <Select onValueChange={field.onChange} value={field.value}>
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Backlog (No Sprint)" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        <SelectItem value={BACKLOG_SPRINT_VALUE}>
                          Backlog (No Sprint)
                        </SelectItem>
                        {assignableSprints.map((sprint) => (
                          <SelectItem key={sprint.id} value={sprint.id}>
                            <span className="flex items-center gap-2">
                              <span>{sprint.title}</span>
                              <span className="text-xs capitalize text-muted-foreground">
                                ({sprint.status})
                              </span>
                            </span>
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            {/* Priority */}
            <FormField
              control={form.control}
              name="priority"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-center gap-4">
                  <FormLabel className="text-right">Priority</FormLabel>
                  <div className="col-span-3">
                    <Select onValueChange={field.onChange} value={field.value}>
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Select priority" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        {PRIORITY_OPTIONS.map((option) => {
                          const {
                            label,
                            icon: PriorityIcon,
                            colorClass,
                          } = PRIORITY_META[option];
                          return (
                            <SelectItem key={option} value={option}>
                              <PriorityIcon
                                className={cn("h-4 w-4", colorClass)}
                              />
                              {label}
                            </SelectItem>
                          );
                        })}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            {/* Due Date */}
            <FormField
              control={form.control}
              name="dueDate"
              render={({ field }) => (
                <FormItem className="grid grid-cols-4 items-center gap-4">
                  <FormLabel className="text-right">Due Date</FormLabel>
                  <div className="col-span-3">
                    <Popover open={dueDateOpen} onOpenChange={setDueDateOpen}>
                      <PopoverTrigger asChild>
                        <FormControl>
                          <Button
                            type="button"
                            variant="outline"
                            className={`justify-start text-left font-normal ${
                              !field.value && "text-muted-foreground"
                            }`}
                          >
                            <CalendarIcon className="mr-2 h-4 w-4" />
                            {field.value
                              ? format(field.value, "PPP")
                              : "Select due date"}
                          </Button>
                        </FormControl>
                      </PopoverTrigger>
                      <PopoverContent className="w-auto p-0" align="start">
                        <Calendar
                          mode="single"
                          selected={field.value}
                          onSelect={(date) => {
                            field.onChange(date);
                            setDueDateOpen(false);
                          }}
                          initialFocus
                          disabled={{ before: new Date() }}
                        />
                      </PopoverContent>
                    </Popover>
                    <FormMessage />
                  </div>
                </FormItem>
              )}
            />

            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                disabled={isSubmitting}
                onClick={() => handleOpenChange(false)}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={isSubmitting}>
                {isSubmitting ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Creating...
                  </>
                ) : (
                  "Create Ticket"
                )}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
