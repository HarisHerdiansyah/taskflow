"use client";

import { useEffect, useState } from "react";
import { Card, CardHeader, CardTitle, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import AddMemberDialog from "./AddMemberDialog";
import DeleteMemberDialog from "./DeleteMemberDialog";
// import TransferMaintainerDialog from "./TransferMaintainerDialog";
import LeaveProjectDialog from "./LeaveProjectDialog";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import {
  ApiResponseVoid,
  getProjectMembers,
  ProjectMemberResponse,
} from "@/lib/api/generated";
import { toast } from "sonner";
import { format } from "date-fns";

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
  const [members, setMembers] = useState<ProjectMemberResponse[]>([]);
  const currentUser = getCurrentUser();
  const me = members.find((m) => m.email === currentUser?.email);
  const isMaintainer = me?.role === "admin" || me?.role === "maintainer";

  useEffect(() => {
    let active = true;

    async function fetchProjectMember() {
      try {
        const { data, error } = await getProjectMembers({
          client: apiClient,
          path: { codePrefix },
        });

        if (!active) return;
        if (error) {
          const apiError = error as Partial<ApiResponseVoid> | undefined;
          toast.error(apiError?.message ?? "Failed to fetch project members.");
          return;
        }

        if (data?.data) {
          setMembers(data.data);
        }
      } catch {
        toast.error("Unable to reach server. Please try again.");
      }
    }

    void fetchProjectMember();

    return () => {
      active = false;
    };
  }, []);

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap justify-between items-center gap-2">
          <CardTitle>Team Members</CardTitle>
          <div className="flex flex-wrap gap-2">
            {/* {isMaintainer && (
              <TransferMaintainerDialog
                members={others}
                onTransferred={transfer}
              />
            )} */}
            <LeaveProjectDialog role={me?.role as ProjectRole} />
            {isMaintainer && <AddMemberDialog />}
          </div>
        </div>
      </CardHeader>
      <CardContent>
        <Table className="table-fixed">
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
            {members.map((m) => (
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
                    {m.role === "member" && <DeleteMemberDialog />}
                  </TableCell>
                )}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </CardContent>
    </Card>
  );
}
