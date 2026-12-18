"use client";

import { useState } from "react";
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
import { archiveProject, type ApiResponseVoid } from "@/lib/api/generated";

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
  const [isArchiving, setIsArchiving] = useState(false);

  function handleOpenChange(nextOpen: boolean) {
    setOpen(nextOpen);
    if (!nextOpen) {
      setConfirm("");
    }
  }

  async function handleArchive() {
    if (confirm !== projectKey || isArchiving) return;

    setIsArchiving(true);
    try {
      const { data, error } = await archiveProject({
        client: apiClient,
        path: { codePrefix: projectKey },
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to archive project.");
        return;
      }

      toast.success(data?.message ?? "Project has been archived.");
      handleOpenChange(false);
      await onArchived?.();
    } catch {
      toast.error("Unable to reach server. Please try again.");
    } finally {
      setIsArchiving(false);
    }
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
          disabled={isArchiving}
        />
        <DialogFooter>
          <Button
            type="button"
            variant="secondary"
            onClick={() => handleOpenChange(false)}
            disabled={isArchiving}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={confirm !== projectKey || isArchiving}
            onClick={() => void handleArchive()}
          >
            {isArchiving ? (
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
