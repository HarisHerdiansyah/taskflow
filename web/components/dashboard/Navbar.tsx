"use client";

import { useState } from "react";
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
import { logout } from "@/lib/api/generated";
import type { ApiResponseVoid } from "@/lib/api/generated/types.gen";
import { apiClient, clearAccessToken } from "@/lib/api/client";

export default function Navbar() {
  const [isOpen, setIsOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);
  const router = useRouter();

  const handleLogout = async () => {
    if (isLoggingOut) return;
    setIsLoggingOut(true);

    try {
      const { data, error } = await logout({ client: apiClient });
      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Logout failed");
      } else {
        toast.success(data?.message ?? "Logged out successfully");
      }
    } catch {
      toast.error("Unable to reach the server. Local session cleared.");
    } finally {
      clearAccessToken();
      setIsLoggingOut(false);
      router.replace("/auth");
    }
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

        <div className="flex items-center gap-2 bg-white rounded-full">
          <DropdownMenu open={isOpen} onOpenChange={setIsOpen}>
            <DropdownMenuTrigger asChild>
              <Button
                variant="ghost"
                size="icon"
                className="rounded-full cursor-pointer"
              >
                <User className="h-5 w-5" color="black" />
                <span className="sr-only">Toggle user menu</span>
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
                disabled={isLoggingOut}
                className="flex cursor-pointer items-center text-destructive focus:text-destructive"
              >
                <LogOut className="mr-2 h-4 w-4" />
                Log out
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </div>
    </nav>
  );
}
