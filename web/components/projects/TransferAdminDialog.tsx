"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Crown, Loader2 } from "lucide-react";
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { ProjectMemberResponse } from "@/lib/api/generated";
import {
  getProjectMembersQueryKey,
  transferAdminMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface TransferAdminDialogProps {
  codePrefix: string;
  members: ProjectMemberResponse[];
}

export default function TransferAdminDialog({
  codePrefix,
  members,
}: TransferAdminDialogProps) {
  const [open, setOpen] = useState(false);
  const [targetUserId, setTargetUserId] = useState<string>("");
  const queryClient = useQueryClient();

  function handleOpenChange(nextOpen: boolean) {
    setOpen(nextOpen);
    if (!nextOpen) {
      setTargetUserId("");
    }
  }

  const transferMutate = useMutation({
    ...transferAdminMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectMembersQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(res?.message ?? "Project ownership transferred.");
      handleOpenChange(false);
    },
    onError: (err) => {
      toast.error(
        getApiErrorMessage(err, "Failed to transfer project ownership."),
      );
    },
  });

  function handleTransfer() {
    if (!targetUserId || transferMutate.isPending) return;
    transferMutate.mutate({
      path: { codePrefix },
      body: { targetUserId },
    });
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger asChild>
        <Button variant="outline" disabled={members.length === 0}>
          <Crown />
          Transfer Ownership
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">
            Transfer Project Ownership
          </DialogTitle>
          <DialogDescription>
            Select a teammate to become the new Project Admin. Your role will
            change to Member, and you will be able to leave the project
            afterward.
          </DialogDescription>
        </DialogHeader>
        <Select
          value={targetUserId}
          onValueChange={setTargetUserId}
          disabled={transferMutate.isPending}
        >
          <SelectTrigger className="w-full">
            <SelectValue placeholder="Select a member" />
          </SelectTrigger>
          <SelectContent>
            {members.map((m) => (
              <SelectItem key={m.userId} value={m.userId}>
                {m.userName} ({m.role})
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <DialogFooter>
          <Button
            type="button"
            variant="secondary"
            disabled={transferMutate.isPending}
            onClick={() => handleOpenChange(false)}
          >
            Cancel
          </Button>
          <Button
            type="button"
            disabled={!targetUserId || transferMutate.isPending}
            onClick={handleTransfer}
          >
            {transferMutate.isPending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                Transferring...
              </>
            ) : (
              "Transfer Ownership"
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
