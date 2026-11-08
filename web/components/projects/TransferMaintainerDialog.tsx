"use client";

import { useState } from "react";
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
import { Crown } from "lucide-react";

interface Props {
  members: { id: string; name: string }[]; // only MEMBERs
  onTransferred?: (newMaintainerId: string) => void;
}

export default function TransferMaintainerDialog({ members, onTransferred }: Props) {
  const [open, setOpen] = useState(false);
  const [target, setTarget] = useState<string>();

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" disabled={members.length === 0}>
          <Crown />
          Transfer Maintainer
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Transfer Maintainer</DialogTitle>
          <DialogDescription>
            The MAINTAINER role will be transferred to the selected member. You will
            automatically become a MEMBER. A project always has exactly one MAINTAINER.
          </DialogDescription>
        </DialogHeader>
        <Select value={target} onValueChange={setTarget}>
          <SelectTrigger className="w-full">
            <SelectValue placeholder="Select member" />
          </SelectTrigger>
          <SelectContent>
            {members.map((m) => (
              <SelectItem key={m.id} value={m.id}>
                {m.name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <DialogFooter>
          <Button variant="secondary" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            disabled={!target}
            onClick={() => {
              if (!target) return;
              // TODO: Call API transfer endpoint
              onTransferred?.(target);
              toast("MAINTAINER role successfully transferred");
              setOpen(false);
            }}
          >
            Transfer
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
