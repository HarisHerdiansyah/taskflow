"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { toast } from "sonner";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Button } from "@/components/ui/button";
import { Kanban, LogOut, User } from "lucide-react";
import { logoutMutation } from "@/lib/api/generated/@tanstack/react-query.gen";
import { apiClient, clearAccessToken, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import NotificationPopover from "./NotificationPopover";

export default function Navbar() {
  const [isOpen, setIsOpen] = useState(false);
  const router = useRouter();
  const queryClient = useQueryClient();
  const currentUser = getCurrentUser();

  const logoutMutate = useMutation({
    ...logoutMutation({ client: apiClient }),
    onSuccess: (data) => {
      toast.success(data?.message ?? "Logged out successfully");
    },
    onError: (error) => {
      toast.error(getApiErrorMessage(error, "Logout failed"));
    },
    onSettled: () => {
      clearAccessToken();
      queryClient.clear();
      router.replace("/auth");
    },
  });

  const handleLogout = () => {
    if (logoutMutate.isPending) return;
    logoutMutate.mutate({});
  };

  return (
    <nav className="border-b bg-primary">
      <div className="flex h-16 items-center justify-between px-4 md:px-6 lg:px-12">
        <Link
          href="/dashboard"
          className="flex items-center gap-2 text-white font-bold text-xl tracking-tight hover:opacity-90 transition-opacity"
        >
          <Kanban className="h-6 w-6" />
          <span>Taskflow</span>
        </Link>

        <div className="flex items-center gap-2.5">
          <NotificationPopover />

          <div className="flex items-center bg-white rounded-full">
            <DropdownMenu open={isOpen} onOpenChange={setIsOpen}>
              <DropdownMenuTrigger asChild>
                <Button variant="ghost" className="rounded-full max-w-48">
                  <User className="h-5 w-5" color="black" />
                  <span className="truncate">@{currentUser?.username}</span>
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuItem asChild>
                  <Link
                    href="/profile"
                    className="flex w-full cursor-pointer items-center"
                  >
                    <User className="mr-2 h-4 w-4" />
                    Profile
                  </Link>
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <DropdownMenuItem
                  onClick={handleLogout}
                  disabled={logoutMutate.isPending}
                  className="flex cursor-pointer items-center text-destructive focus:text-destructive"
                >
                  <LogOut className="mr-2 h-4 w-4" />
                  Log out
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </div>
      </div>
    </nav>
  );
}
