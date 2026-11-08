"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTrigger,
  DialogTitle,
  DialogFooter,
} from "@/components/ui/dialog";
import { Trash } from "lucide-react";

export default function DeleteMemberDialog() {
  const [open, setOpen] = useState(false);

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="icon" variant="destructive" className="cursor-pointer">
          <Trash />
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Remove Member</DialogTitle>
        </DialogHeader>
        <p>This member will be removed from the project.</p>
        <DialogFooter>
          <Button variant="secondary" className="cursor-pointer" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button variant="destructive" className="cursor-pointer" onClick={() => setOpen(false)}>
            Remove
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
