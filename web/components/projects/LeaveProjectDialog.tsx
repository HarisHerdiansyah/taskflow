"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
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
import { LogOut } from "lucide-react";
import type { ProjectMemberResponse } from "@/lib/api/generated";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import {
  leaveProjectMutation,
  getProjectListQueryKey,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { apiClient } from "@/lib/api/client";

type ProjectRole = ProjectMemberResponse["role"];

interface LeaveProjectDialogProps {
  role: ProjectRole;
  codePrefix: string;
}

export default function LeaveProjectDialog({
  role,
  codePrefix,
}: LeaveProjectDialogProps) {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();

  const leaveProjectMutate = useMutation({
    ...leaveProjectMutation({ client: apiClient }),
    onSuccess: (data) => {
      toast.success(data.message ?? "Successfully leave from project.");
      router.replace("/dashboard");
      queryClient.invalidateQueries({
        queryKey: getProjectListQueryKey(),
      });
    },
    onError: (error) => {
      toast.error(
        error.message ?? "Can't leave from project. Something wrong.",
      );
    },
  });

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" disabled={role === "admin"}>
          <LogOut />
          Leave Project
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Leave Project</DialogTitle>
          <DialogDescription>
            You will leave this project and lose access to the board.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button variant="secondary" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            variant="destructive"
            onClick={() => leaveProjectMutate.mutate({ path: { codePrefix } })}
          >
            Leave
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
