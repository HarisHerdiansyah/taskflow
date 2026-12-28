"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { SprintResponse } from "@/lib/api/generated";
import {
  deleteSprintMutation,
  getProjectSprintsQueryKey,
  getProjectTicketListQueryKey,
  getProjectTicketsQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface DeleteSprintDialogProps {
  codePrefix: string;
  sprint: SprintResponse | null;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

export default function DeleteSprintDialog({
  codePrefix,
  sprint,
  open,
  onOpenChange,
}: DeleteSprintDialogProps) {
  const queryClient = useQueryClient();

  const deleteMutate = useMutation({
    ...deleteSprintMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await Promise.all([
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
      toast.success(res?.message ?? "Sprint deleted.");
      onOpenChange(false);
    },
    onError: (error) => {
      toast.error(getApiErrorMessage(error, "Failed to delete sprint."));
    },
  });

  function handleDelete() {
    if (!sprint || deleteMutate.isPending) return;
    deleteMutate.mutate({
      path: { codePrefix, sprintId: sprint.id },
    });
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[440px]">
        <DialogHeader>
          <DialogTitle>Delete Sprint</DialogTitle>
          <DialogDescription>
            Are you sure you want to delete sprint <b>{sprint?.title}</b>? Any
            tickets assigned to this sprint will be moved back to the backlog.
            This action cannot be undone.
          </DialogDescription>
        </DialogHeader>

        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={deleteMutate.isPending}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={deleteMutate.isPending}
            onClick={handleDelete}
          >
            {deleteMutate.isPending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                Deleting...
              </>
            ) : (
              "Delete Sprint"
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
