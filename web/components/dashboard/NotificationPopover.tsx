"use client";

import { useState } from "react";
import { formatDistanceToNow } from "date-fns";
import {
  AtSign,
  Bell,
  CheckCheck,
  MailPlus,
  MessageSquare,
  ShieldAlert,
  Ticket,
  UserMinus,
} from "lucide-react";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Separator } from "@/components/ui/separator";
import { cn } from "@/lib/utils";

export type NotificationType =
  | "project_invitation"
  | "ticket_assigned"
  | "comment_mention"
  | "ticket_comment"
  | "role_changed"
  | "ownership_transferred"
  | "member_kicked";

export interface NotificationItem {
  id: string;
  type: NotificationType;
  content: string;
  targetUrl?: string | null;
  count: number;
  isRead: boolean;
  lastEventAt: string;
}

const NOTIFICATION_ICON: Record<NotificationType, typeof Bell> = {
  project_invitation: MailPlus,
  ticket_assigned: Ticket,
  comment_mention: AtSign,
  ticket_comment: MessageSquare,
  role_changed: ShieldAlert,
  ownership_transferred: ShieldAlert,
  member_kicked: UserMinus,
};

const MOCK_NOTIFICATIONS: NotificationItem[] = [
  {
    id: "mock-notif-1",
    type: "comment_mention",
    content: "Jane Admin mentioned you in TS-12: \"Tolong cek API pagination-nya ya\"",
    targetUrl: "/tickets/TS-12",
    count: 2,
    isRead: false,
    lastEventAt: new Date(Date.now() - 5 * 60 * 1000).toISOString(),
  },
];

export default function NotificationPopover() {
  const [open, setOpen] = useState(false);

  // TODO(FR-20): Replace local mock state with TanStack Query hooks once the notifications API is ready.
  const [notifications, setNotifications] =
    useState<NotificationItem[]>(MOCK_NOTIFICATIONS);
  const unreadCount = notifications.filter((item) => !item.isRead).length;
  const unreadLabel = unreadCount > 99 ? "99+" : String(unreadCount);

  function handleMarkAllAsRead() {
    setNotifications((prev) => prev.map((item) => ({ ...item, isRead: true })));
  }

  function handleItemClick(item: NotificationItem) {
    if (!item.isRead) {
      setNotifications((prev) =>
        prev.map((n) => (n.id === item.id ? { ...n, isRead: true } : n)),
      );
    }
    setOpen(false);
  }

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label="Notifications"
          className="relative rounded-full bg-white text-foreground hover:bg-white/90"
        >
          <Bell className="h-4 w-4" />
          {unreadCount > 0 && (
            <span className="absolute -top-1 -right-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-semibold leading-none text-white">
              {unreadLabel}
            </span>
          )}
        </Button>
      </PopoverTrigger>

      <PopoverContent
        align="end"
        className="w-[calc(100vw-2rem)] max-w-sm p-0 overflow-hidden"
      >
        <div className="flex items-center justify-between px-4 py-3">
          <div className="flex items-center gap-2">
            <h2 className="text-sm font-semibold">Notifications</h2>
            {unreadCount > 0 && (
              <Badge variant="secondary" className="text-[11px] px-1.5 py-0">
                {unreadLabel}
              </Badge>
            )}
          </div>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            className="h-7 px-2 text-xs text-muted-foreground"
            disabled={unreadCount === 0}
            onClick={handleMarkAllAsRead}
          >
            <CheckCheck className="h-3.5 w-3.5" />
            Mark all read
          </Button>
        </div>

        <Separator />

        {notifications.length === 0 ? (
          <div className="flex flex-col items-center justify-center gap-2 px-4 py-10 text-center">
            <Bell className="h-7 w-7 text-muted-foreground/60" />
            <p className="text-sm font-medium">You&apos;re all caught up</p>
            <p className="text-xs text-muted-foreground">
              New mentions, ticket assignments, and project updates will appear
              here.
            </p>
          </div>
        ) : (
          <ul className="max-h-80 overflow-y-auto divide-y">
            {notifications.map((item) => {
              const Icon = NOTIFICATION_ICON[item.type] ?? Bell;
              const innerContent = (
                <div
                  className={cn(
                    "flex items-start gap-3 px-4 py-3 text-left transition-colors hover:bg-muted/60",
                    !item.isRead && "bg-primary/5",
                  )}
                >
                  <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-muted text-muted-foreground">
                    <Icon className="h-4 w-4" />
                  </div>
                  <div className="min-w-0 flex-1 space-y-1">
                    <p
                      className={cn(
                        "text-xs leading-snug break-words",
                        !item.isRead && "font-medium text-foreground",
                      )}
                    >
                      {item.content}
                    </p>
                    <div className="flex items-center gap-2 text-[11px] text-muted-foreground">
                      <span>
                        {formatDistanceToNow(new Date(item.lastEventAt), {
                          addSuffix: true,
                        })}
                      </span>
                      {item.count > 1 && (
                        <Badge
                          variant="secondary"
                          className="h-4 px-1.5 text-[10px]"
                        >
                          +{item.count}
                        </Badge>
                      )}
                    </div>
                  </div>
                  {!item.isRead && (
                    <span className="mt-2 h-2 w-2 shrink-0 rounded-full bg-primary" />
                  )}
                </div>
              );

              return (
                <li key={item.id}>
                  {item.targetUrl ? (
                    <Link
                      href={item.targetUrl}
                      onClick={() => handleItemClick(item)}
                      className="block"
                    >
                      {innerContent}
                    </Link>
                  ) : (
                    <button
                      type="button"
                      onClick={() => handleItemClick(item)}
                      className="block w-full"
                    >
                      {innerContent}
                    </button>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </PopoverContent>
    </Popover>
  );
}
