"use client";

import { useState } from "react";
import { toast } from "sonner";
import { Laptop, Smartphone } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";

type Session = {
  id: string;
  device: string;
  location: string;
  lastActive: string;
  current: boolean;
  mobile?: boolean;
};

// TODO: Replace with real session data from API
const INITIAL: Session[] = [
  { id: "s1", device: "Chrome on Linux", location: "Jakarta, ID", lastActive: "Just now", current: true },
  { id: "s2", device: "Safari on iPhone", location: "Bandung, ID", lastActive: "2 hours ago", current: false, mobile: true },
  { id: "s3", device: "Firefox on Windows", location: "Surabaya, ID", lastActive: "3 days ago", current: false },
];

export default function ActiveSessions() {
  const [sessions, setSessions] = useState(INITIAL);

  const revoke = (id: string) => {
    // TODO: Call API revoke endpoint
    setSessions((s) => s.filter((x) => x.id !== id));
    toast("Session revoked");
  };

  return (
    <ul className="space-y-3">
      {sessions.map((s) => (
        <li key={s.id} className="flex items-center justify-between rounded-md border p-3">
          <div className="flex items-center gap-3">
            {s.mobile ? <Smartphone className="h-5 w-5" /> : <Laptop className="h-5 w-5" />}
            <div className="text-sm">
              <p className="font-medium">
                {s.device} {s.current && <Badge variant="secondary">This device</Badge>}
              </p>
              <p className="text-muted-foreground">
                {s.location} · {s.lastActive}
              </p>
            </div>
          </div>
          {!s.current && (
            <Button variant="outline" size="sm" onClick={() => revoke(s.id)}>
              Revoke
            </Button>
          )}
        </li>
      ))}
    </ul>
  );
}
