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

type ProjectRole = ProjectMemberResponse["role"];

export default function LeaveProjectDialog({ role }: { role: ProjectRole }) {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const isMaintainer = role === "admin" || role === "maintainer";

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" disabled={isMaintainer}>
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
            onClick={() => {
              // TODO: Call API leave endpoint
              toast("You have left the project");
              setOpen(false);
              router.push("/dashboard");
            }}
          >
            Leave
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
