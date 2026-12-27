"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Archive, Loader2 } from "lucide-react";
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
import { Input } from "@/components/ui/input";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import {
  archiveProjectMutation,
  getMyActiveTicketsQueryKey,
  getProjectInfoQueryKey,
  getProjectListQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";

interface DeleteProjectDialogProps {
  projectKey: string;
  onArchived?: () => void | Promise<void>;
}

export default function DeleteProjectDialog({
  projectKey,
  onArchived,
}: DeleteProjectDialogProps) {
  const [open, setOpen] = useState(false);
  const [confirm, setConfirm] = useState("");
  const queryClient = useQueryClient();

  function handleOpenChange(nextOpen: boolean) {
    setOpen(nextOpen);
    if (!nextOpen) {
      setConfirm("");
    }
  }

  const archiveMutate = useMutation({
    ...archiveProjectMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: getProjectInfoQueryKey({
            client: apiClient,
            path: { codePrefix: projectKey },
          }),
        }),
        queryClient.invalidateQueries({
          queryKey: getProjectListQueryKey({ client: apiClient }),
        }),
        queryClient.invalidateQueries({
          queryKey: getMyActiveTicketsQueryKey({ client: apiClient }),
        }),
      ]);
      toast.success(data?.message ?? "Project has been archived.");
      handleOpenChange(false);
      await onArchived?.();
    },
    onError: (error) => {
      toast.error(getApiErrorMessage(error, "Failed to archive project."));
    },
  });

  function handleArchive() {
    if (confirm !== projectKey || archiveMutate.isPending) return;
    archiveMutate.mutate({ path: { codePrefix: projectKey } });
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger asChild>
        <Button type="button" variant="destructive">
          <Archive />
          Archive Project
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Archive Project</DialogTitle>
          <DialogDescription>
            This project will become read-only: members cannot add tickets,
            invite new members, or edit project settings, though members can
            still leave and admins can unarchive it later. Type{" "}
            <b>{projectKey}</b> to confirm.
          </DialogDescription>
        </DialogHeader>
        <Input
          value={confirm}
          onChange={(e) => setConfirm(e.target.value)}
          placeholder={projectKey}
          disabled={archiveMutate.isPending}
        />
        <DialogFooter>
          <Button
            type="button"
            variant="secondary"
            onClick={() => handleOpenChange(false)}
            disabled={archiveMutate.isPending}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={confirm !== projectKey || archiveMutate.isPending}
            onClick={handleArchive}
          >
            {archiveMutate.isPending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                Archiving...
              </>
            ) : (
              "Archive"
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
