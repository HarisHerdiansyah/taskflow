"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2, UserRoundPen } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { ProjectMemberResponse } from "@/lib/api/generated";
import {
  getProjectMembersQueryKey,
  updateMemberRoleMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

type ProjectRole = ProjectMemberResponse["role"];

interface ManageRoleDropdownProps {
  codePrefix: string;
  userId: string;
  currentRole: ProjectRole;
  disabled?: boolean;
}

export default function ManageRoleDropdown({
  codePrefix,
  userId,
  currentRole,
  disabled = false,
}: ManageRoleDropdownProps) {
  const queryClient = useQueryClient();

  const updateRoleMutate = useMutation({
    ...updateMemberRoleMutation({ client: apiClient }),
    onSuccess: async (res) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectMembersQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(res?.message ?? "Member role updated.");
    },
    onError: (err) => {
      toast.error(getApiErrorMessage(err, "Failed to update member role."));
    },
  });

  const isDisabled =
    disabled || currentRole === "admin" || updateRoleMutate.isPending;

  function handleRoleChange(role: "maintainer" | "member") {
    if (isDisabled || currentRole === role) return;
    updateRoleMutate.mutate({
      path: { codePrefix },
      body: { userId, role },
    });
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          disabled={isDisabled}
          aria-label="Manage member role"
        >
          {updateRoleMutate.isPending ? (
            <Loader2 className="h-4 w-4 animate-spin" />
          ) : (
            <UserRoundPen className="h-4 w-4" />
          )}
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        <DropdownMenuItem
          className="cursor-pointer"
          disabled={currentRole === "maintainer" || updateRoleMutate.isPending}
          onClick={() => handleRoleChange("maintainer")}
        >
          Promote to Maintainer
        </DropdownMenuItem>
        <DropdownMenuItem
          className="cursor-pointer"
          disabled={currentRole === "member" || updateRoleMutate.isPending}
          onClick={() => handleRoleChange("member")}
        >
          Demote to Member
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
