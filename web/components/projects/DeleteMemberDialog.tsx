"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2, Trash2 } from "lucide-react";
import { toast } from "sonner";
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
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import {
  getProjectMembersQueryKey,
  kickProjectMemberMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface DeleteMemberDialogProps {
  codePrefix: string;
  userId: string;
  memberName: string;
  disabled?: boolean;
}

export default function DeleteMemberDialog({
  codePrefix,
  userId,
  memberName,
  disabled = false,
}: DeleteMemberDialogProps) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();

  const kickMutate = useMutation({
    ...kickProjectMemberMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectMembersQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(res?.message ?? "Member removed from the project.");
      setOpen(false);
    },
    onError: (err) => {
      toast.error(getApiErrorMessage(err, "Failed to remove member."));
    },
  });

  function handleRemove() {
    if (disabled || kickMutate.isPending) return;
    kickMutate.mutate({
      path: { codePrefix },
      body: { userId },
    });
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button
          type="button"
          size="icon"
          variant="ghost"
          disabled={disabled}
          aria-label={`Remove ${memberName}`}
        >
          <Trash2 className="h-4 w-4 text-destructive" />
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Remove Member</DialogTitle>
          <DialogDescription>
            {memberName} will be removed from this project and lose access to
            its board.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            type="button"
            variant="secondary"
            disabled={kickMutate.isPending}
            onClick={() => setOpen(false)}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={disabled || kickMutate.isPending}
            onClick={handleRemove}
          >
            {kickMutate.isPending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                Removing...
              </>
            ) : (
              "Remove"
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
