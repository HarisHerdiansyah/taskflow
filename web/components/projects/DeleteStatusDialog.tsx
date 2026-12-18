"use client";

import { useEffect, useState } from "react";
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
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { TicketStatusResponse } from "@/lib/api/generated";
import {
  deleteTicketStatusMutation,
  getTicketStatusesQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface DeleteStatusDialogProps {
  codePrefix: string;
  status: TicketStatusResponse | null;
  otherStatuses: TicketStatusResponse[];
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onDeleted?: () => void | Promise<void>;
}

export default function DeleteStatusDialog({
  codePrefix,
  status,
  otherStatuses,
  open,
  onOpenChange,
  onDeleted,
}: DeleteStatusDialogProps) {
  const [targetStatusId, setTargetStatusId] = useState("");
  const queryClient = useQueryClient();

  const ticketCount = status?.ticketCount ?? 0;
  const requiresReassignment = ticketCount > 0;

  useEffect(() => {
    if (!open) {
      setTargetStatusId("");
    }
  }, [open, status?.id]);

  const deleteMutate = useMutation({
    ...deleteTicketStatusMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await queryClient.invalidateQueries({
        queryKey: getTicketStatusesQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(data?.message ?? "Workflow status deleted.");
      onOpenChange(false);
      await onDeleted?.();
    },
    onError: (error) => {
      toast.error(getApiErrorMessage(error, "Failed to delete workflow stage."));
    },
  });

  function handleDelete() {
    if (!status || deleteMutate.isPending) return;
    if (requiresReassignment && !targetStatusId) return;

    deleteMutate.mutate({
      path: { codePrefix, statusId: status.id },
      query: requiresReassignment ? { targetStatusId } : undefined,
    });
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[440px]">
        <DialogHeader>
          <DialogTitle>Delete Workflow Stage</DialogTitle>
          <DialogDescription>
            {requiresReassignment ? (
              <>
                Stage <b>{status?.name}</b> currently contains{" "}
                <b>{ticketCount}</b> active ticket(s). Select another stage to
                move them before deleting.
              </>
            ) : (
              <>
                Are you sure you want to delete stage <b>{status?.name}</b>?
                This action cannot be undone.
              </>
            )}
          </DialogDescription>
        </DialogHeader>

        {requiresReassignment && (
          <div className="space-y-2 py-2">
            <Label htmlFor="target-status-select">
              Move existing tickets to
            </Label>
            <Select value={targetStatusId} onValueChange={setTargetStatusId}>
              <SelectTrigger id="target-status-select">
                <SelectValue placeholder="Select destination stage" />
              </SelectTrigger>
              <SelectContent>
                {otherStatuses.map((option) => (
                  <SelectItem key={option.id} value={option.id}>
                    <span className="inline-flex items-center gap-2">
                      <span
                        className="inline-block size-3 rounded-full shrink-0"
                        style={{ backgroundColor: option.colorHex }}
                      />
                      <span>{option.name}</span>
                    </span>
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        )}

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
            disabled={
              deleteMutate.isPending ||
              (requiresReassignment && !targetStatusId)
            }
            onClick={handleDelete}
          >
            {deleteMutate.isPending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                Deleting...
              </>
            ) : (
              "Delete Stage"
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
