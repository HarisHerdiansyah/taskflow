import Link from "next/link";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Ticket, Users } from "lucide-react";
import type { ProjectAggregateResponse } from "@/lib/api/generated";

type ProjectStatus = ProjectAggregateResponse["projectStatus"];

interface ProjectCardProps {
  codePrefix: string;
  title: string;
  description: string;
  totalTickets: number;
  totalMembers: number;
  status: ProjectStatus;
}

const STATUS_CONFIG: Record<
  ProjectStatus,
  { label: string; className: string }
> = {
  on_going: {
    label: "On Going",
    className:
      "bg-green-100 text-green-800 dark:bg-green-900 dark:text-green-300",
  },
  on_hold: {
    label: "On Hold",
    className:
      "bg-amber-100 text-amber-800 dark:bg-amber-900 dark:text-amber-300",
  },
  done: {
    label: "Done",
    className: "bg-blue-100 text-blue-800 dark:bg-blue-900 dark:text-blue-300",
  },
  archived: {
    label: "Archived",
    className:
      "bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
  },
};

export default function ProjectCard({
  codePrefix,
  title,
  description,
  totalTickets,
  totalMembers,
  status,
}: ProjectCardProps) {
  const statusInfo = STATUS_CONFIG[status];

  return (
    <Card className="overflow-hidden transition-all hover:shadow-md">
      <Link href={`/projects/${codePrefix}`}>
        <CardHeader className="pb-2">
          <div className="flex items-start justify-between">
            <h3 className="font-semibold text-lg line-clamp-1">{title}</h3>
            <Badge variant="outline" className={statusInfo.className}>
              {statusInfo.label}
            </Badge>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <p className="text-sm text-muted-foreground line-clamp-2">
            {description}
          </p>
          <div className="flex items-center gap-4 text-sm text-muted-foreground">
            <div className="flex items-center gap-1">
              <Ticket className="h-4 w-4" />
              <span>{totalTickets} tickets</span>
            </div>
            <div className="flex items-center gap-1">
              <Users className="h-4 w-4" />
              <span>{totalMembers} members</span>
            </div>
          </div>
        </CardContent>
      </Link>
    </Card>
  );
}
