"use client";

import { useEffect } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { Loader2 } from "lucide-react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Button } from "@/components/ui/button";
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
  FormDescription,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";
import type { TicketStatusResponse } from "@/lib/api/generated";
import {
  createTicketStatusMutation,
  getTicketStatusesQueryKey,
  updateTicketStatusMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

const DEFAULT_COLOR_HEX = "#64748B";
const HEX_REGEX = /^#[0-9A-Fa-f]{6}$/;

const statusFormSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Status name is required.")
    .max(50, "Status name must be between 1 and 50 characters."),
  colorHex: z
    .string()
    .trim()
    .regex(HEX_REGEX, "Color must be a valid hex code (e.g. #64748B)."),
  isDone: z.boolean(),
});

type StatusFormValues = z.infer<typeof statusFormSchema>;

interface WorkflowStatusDialogProps {
  codePrefix: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  status: TicketStatusResponse | null;
  onSaved?: () => void | Promise<void>;
}

export default function WorkflowStatusDialog({
  codePrefix,
  open,
  onOpenChange,
  status,
  onSaved,
}: WorkflowStatusDialogProps) {
  const queryClient = useQueryClient();
  const isEditing = status !== null;

  const form = useForm<StatusFormValues>({
    resolver: zodResolver(statusFormSchema),
    defaultValues: {
      name: "",
      colorHex: DEFAULT_COLOR_HEX,
      isDone: false,
    },
  });

  useEffect(() => {
    if (!open) return;
    form.reset({
      name: status?.name ?? "",
      colorHex: status?.colorHex ?? DEFAULT_COLOR_HEX,
      isDone: status?.isDone ?? false,
    });
  }, [open, status, form]);

  const invalidateStatuses = () =>
    queryClient.invalidateQueries({
      queryKey: getTicketStatusesQueryKey({
        client: apiClient,
        path: { codePrefix },
      }),
    });

  const createMutate = useMutation({
    ...createTicketStatusMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await invalidateStatuses();
      toast.success(data?.message ?? "Workflow status created.");
      onOpenChange(false);
      await onSaved?.();
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to save workflow stage.",
      );
    },
  });

  const updateMutate = useMutation({
    ...updateTicketStatusMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await invalidateStatuses();
      toast.success(data?.message ?? "Workflow status updated.");
      onOpenChange(false);
      await onSaved?.();
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to save workflow stage.",
      );
    },
  });

  const isSubmitting = createMutate.isPending || updateMutate.isPending;
  const watchedName = form.watch("name");
  const watchedColor = form.watch("colorHex");
  const previewHex = HEX_REGEX.test(watchedColor)
    ? watchedColor.toUpperCase()
    : DEFAULT_COLOR_HEX;

  function onSubmit(values: StatusFormValues) {
    const payload = {
      name: values.name.trim(),
      colorHex: values.colorHex.trim().toUpperCase(),
      isDone: values.isDone,
    };

    if (isEditing) {
      updateMutate.mutate({
        path: { codePrefix, statusId: status.id },
        body: payload,
      });
    } else {
      createMutate.mutate({
        path: { codePrefix },
        body: payload,
      });
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[440px]">
        <DialogHeader>
          <DialogTitle>
            {isEditing ? "Edit Workflow Stage" : "Add Workflow Stage"}
          </DialogTitle>
          <DialogDescription>
            Customize how this status column appears on the Kanban board.
          </DialogDescription>
        </DialogHeader>

        <Form {...form}>
          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4">
            <div
              className="w-full rounded-md px-3 py-2 flex items-center justify-between text-white font-semibold text-sm transition-colors"
              style={{ backgroundColor: previewHex }}
            >
              <span className="truncate">
                {watchedName.trim() || "STAGE NAME"}
              </span>
              <span className="text-xs font-mono opacity-90">{previewHex}</span>
            </div>

            <FormField
              control={form.control}
              name="name"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Stage Name</FormLabel>
                  <FormControl>
                    <Input placeholder="e.g. IN REVIEW" {...field} />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <FormField
              control={form.control}
              name="colorHex"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Column Color</FormLabel>
                  <div className="flex items-center gap-3">
                    <input
                      type="color"
                      aria-label="Pick column color"
                      value={previewHex}
                      onChange={(e) =>
                        field.onChange(e.target.value.toUpperCase())
                      }
                      className="h-9 w-12 cursor-pointer rounded-md border border-input bg-transparent p-1"
                    />
                    <FormControl>
                      <Input
                        placeholder="#64748B"
                        maxLength={7}
                        className="font-mono uppercase"
                        {...field}
                        onChange={(e) =>
                          field.onChange(e.target.value.toUpperCase())
                        }
                      />
                    </FormControl>
                  </div>
                  <FormMessage />
                </FormItem>
              )}
            />

            <FormField
              control={form.control}
              name="isDone"
              render={({ field }) => (
                <FormItem className="flex items-center justify-between rounded-md border p-3">
                  <div className="space-y-0.5 pr-4">
                    <FormLabel className="text-sm font-medium">
                      Mark as Done stage
                    </FormLabel>
                    <FormDescription className="text-xs">
                      Tickets in this column count as completed on the
                      dashboard.
                    </FormDescription>
                  </div>
                  <FormControl>
                    <Switch
                      checked={field.value}
                      onCheckedChange={field.onChange}
                    />
                  </FormControl>
                </FormItem>
              )}
            />

            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                onClick={() => onOpenChange(false)}
                disabled={isSubmitting}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={isSubmitting}>
                {isSubmitting ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Saving...
                  </>
                ) : isEditing ? (
                  "Save Changes"
                ) : (
                  "Create Stage"
                )}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
