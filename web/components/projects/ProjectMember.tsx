"use client";

import { useState } from "react";
import {
  Card,
  CardHeader,
  CardTitle,
  CardContent,
} from "@/components/ui/card";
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
import TransferMaintainerDialog from "./TransferMaintainerDialog";
import LeaveProjectDialog from "./LeaveProjectDialog";
import { CURRENT_ROLE } from "@/lib/mock-session";
import type { ProjectRole } from "@/lib/ticket-status";

type Member = {
  id: string;
  name: string;
  email: string;
  role: ProjectRole;
  joinedAt: string;
};

// TODO: Replace with real API data. Id "1" represents current active user.
const CURRENT_USER_ID = "1";
const INITIAL_MEMBERS: Member[] = [
  { id: "1", name: "John Doe", email: "john.doe@example.com", role: CURRENT_ROLE, joinedAt: "2026-10-01" },
  { id: "2", name: "Jane Smith", email: "jane.smith@example.com", role: "MEMBER", joinedAt: "2026-10-03" },
  { id: "3", name: "Alex Johnson", email: "alex.johnson@example.com", role: "MEMBER", joinedAt: "2026-10-05" },
];

export default function ProjectMember() {
  const [members, setMembers] = useState(INITIAL_MEMBERS);
  const me = members.find((m) => m.id === CURRENT_USER_ID)!;
  const isMaintainer = me.role === "MAINTAINER";
  const others = members.filter((m) => m.role === "MEMBER" && m.id !== me.id);

  const transfer = (newId: string) =>
    setMembers((list) =>
      list.map((m) =>
        m.id === newId
          ? { ...m, role: "MAINTAINER" }
          : m.id === me.id
          ? { ...m, role: "MEMBER" }
          : m
      )
    );

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap justify-between items-center gap-2">
          <CardTitle>Team Members</CardTitle>
          <div className="flex flex-wrap gap-2">
            {isMaintainer && (
              <TransferMaintainerDialog members={others} onTransferred={transfer} />
            )}
            <LeaveProjectDialog role={me.role} />
            {isMaintainer && <AddMemberDialog />}
          </div>
        </div>
        {isMaintainer && (
          <p className="text-sm text-muted-foreground">
            The MAINTAINER cannot leave directly. Please transfer the role first,
            or delete the project if you are the sole member.
          </p>
        )}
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
              <TableRow key={m.id}>
                <TableCell>
                  {m.name}
                  {m.id === me.id && " (you)"}
                </TableCell>
                <TableCell>{m.email}</TableCell>
                <TableCell>
                  <Badge variant={m.role === "MAINTAINER" ? "default" : "secondary"}>
                    {m.role}
                  </Badge>
                </TableCell>
                <TableCell>{m.joinedAt}</TableCell>
                {isMaintainer && (
                  <TableCell>
                    {m.role === "MEMBER" && <DeleteMemberDialog />}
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
