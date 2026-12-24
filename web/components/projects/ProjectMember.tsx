"use client";

import { useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { format } from "date-fns";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import type { ProjectMemberResponse } from "@/lib/api/generated";
import { getProjectMembersOptions } from "@/lib/api/generated/@tanstack/react-query.gen";
import DeleteMemberDialog from "./DeleteMemberDialog";
import LeaveProjectDialog from "./LeaveProjectDialog";
import ManageRoleDropdown from "./ManageRoleDropdown";
import ProjectInvitations from "./ProjectInvitations";
import TransferAdminDialog from "./TransferAdminDialog";
import { projectInfoQueryOptions } from "./queries";

interface ProjectMemberProps {
  codePrefix: string;
}

type ProjectRole = ProjectMemberResponse["role"];

const ROLE_BADGE_CONFIG: Record<
  ProjectRole,
  { label: string; className: string }
> = {
  admin: {
    label: "Admin",
    className:
      "bg-purple-100 text-purple-800 dark:bg-purple-900 dark:text-purple-300",
  },
  maintainer: {
    label: "Maintainer",
    className: "bg-blue-100 text-blue-800 dark:bg-blue-900 dark:text-blue-300",
  },
  member: {
    label: "Member",
    className:
      "bg-slate-100 text-slate-800 dark:bg-slate-800 dark:text-slate-300",
  },
};

export default function ProjectMember({ codePrefix }: ProjectMemberProps) {
  const { data, isError, error } = useQuery(
    getProjectMembersOptions({ client: apiClient, path: { codePrefix } }),
  );
  const infoQuery = useQuery(projectInfoQueryOptions(codePrefix));

  useEffect(() => {
    if (isError) {
      toast.error(
        getApiErrorMessage(error, "Failed to fetch project members."),
      );
    }
  }, [isError, error]);

  const members = data?.data ?? [];
  const currentUser = getCurrentUser();
  const me = members.find((m) => m.email === currentUser?.email);
  const restMember = members.filter((m) => m.userId !== me?.userId);
  const isMaintainer = me?.role === "admin" || me?.role === "maintainer";
  const isArchived = infoQuery.data?.data?.status === "archived";

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <div className="flex flex-wrap justify-between items-center gap-2">
            <CardTitle>Team Members</CardTitle>
            <div className="flex flex-wrap gap-2">
              {me?.role === "admin" && (
                <TransferAdminDialog
                  codePrefix={codePrefix}
                  members={restMember}
                />
              )}
              <LeaveProjectDialog
                role={me?.role as ProjectRole}
                codePrefix={codePrefix}
              />
            </div>
          </div>
        </CardHeader>
        <CardContent>
          <Table className="table-auto">
            <TableHeader>
              <TableRow>
                <TableHead>Name</TableHead>
                <TableHead>Email</TableHead>
                <TableHead>Role</TableHead>
                <TableHead>Joined</TableHead>
                {isMaintainer && <TableHead>Action</TableHead>}
              </TableRow>
            </TableHeader>
            <TableBody>
              {members.map((m) => {
                const canKick =
                  me?.role === "admin"
                    ? m.role !== "admin"
                    : me?.role === "maintainer" && m.role === "member";

                return (
                  <TableRow key={m.email}>
                    <TableCell>
                      {m.userName} {me?.userName === m.userName && "(You)"}
                    </TableCell>
                    <TableCell>{m.email}</TableCell>
                    <TableCell>
                      <Badge
                        variant="outline"
                        className={ROLE_BADGE_CONFIG[m.role].className}
                      >
                        {ROLE_BADGE_CONFIG[m.role].label}
                      </Badge>
                    </TableCell>
                    <TableCell>
                      {format(new Date(m.joinedAt), "dd MMM yyyy, HH:mm")}
                    </TableCell>
                    {isMaintainer && (
                      <TableCell>
                        {m.role !== "admin" && (
                          <div className="flex items-center gap-1">
                            {me?.role === "admin" && (
                              <ManageRoleDropdown
                                codePrefix={codePrefix}
                                currentRole={m.role}
                                userId={m.userId}
                                disabled={isArchived}
                              />
                            )}
                            {canKick && (
                              <DeleteMemberDialog
                                codePrefix={codePrefix}
                                userId={m.userId}
                                memberName={m.userName}
                                disabled={isArchived}
                              />
                            )}
                          </div>
                        )}
                      </TableCell>
                    )}
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </CardContent>
      </Card>

      {isMaintainer && (
        <ProjectInvitations
          codePrefix={codePrefix}
          isArchived={isArchived}
          enabled={isMaintainer}
        />
      )}
    </div>
  );
}
