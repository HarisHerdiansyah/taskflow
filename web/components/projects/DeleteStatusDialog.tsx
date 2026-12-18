"use client";

import { useEffect, useState } from "react";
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
import {
  deleteTicketStatus,
  type ApiResponseVoid,
  type TicketStatusResponse,
} from "@/lib/api/generated";

interface DeleteStatusDialogProps {
  codePrefix: string;
  status: TicketStatusResponse | null;
  otherStatuses: TicketStatusResponse[];
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onDeleted: () => void | Promise<void>;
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
  const [isDeleting, setIsDeleting] = useState(false);

  const ticketCount = status?.ticketCount ?? 0;
  const requiresReassignment = ticketCount > 0;

  useEffect(() => {
    if (!open) {
      setTargetStatusId("");
    }
  }, [open, status?.id]);

  async function handleDelete() {
    if (!status) return;
    if (requiresReassignment && !targetStatusId) return;

    setIsDeleting(true);
    try {
      const { data, error } = await deleteTicketStatus({
        client: apiClient,
        path: { codePrefix, statusId: status.id },
        query: requiresReassignment ? { targetStatusId } : undefined,
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to delete workflow stage.");
        return;
      }

      toast.success(data?.message ?? "Workflow status deleted.");
      onOpenChange(false);
      await onDeleted();
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsDeleting(false);
    }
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
            <Label htmlFor="target-status-select">Move existing tickets to</Label>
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
            disabled={isDeleting}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={isDeleting || (requiresReassignment && !targetStatusId)}
            onClick={() => void handleDelete()}
          >
            {isDeleting ? (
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
