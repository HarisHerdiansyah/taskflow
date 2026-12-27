import Link from "next/link";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Ticket, Users } from "lucide-react";
import type { ProjectAggregateResponse } from "@/lib/api/generated";
import { cn } from "@/lib/utils";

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
    <Card className="overflow-hidden py-0 gap-0 transition-all hover:shadow-md hover:border-foreground/20">
      <Link href={`/projects/${codePrefix}`} className="block p-4 space-y-2.5">
        <div className="flex items-center justify-between gap-2">
          <h3 className="font-semibold text-sm leading-snug line-clamp-1">
            {title}
          </h3>
          <Badge
            variant="outline"
            className={cn("shrink-0 text-[11px] px-2 py-0", statusInfo.className)}
          >
            {statusInfo.label}
          </Badge>
        </div>
        <p className="text-xs text-muted-foreground line-clamp-1">
          {description}
        </p>
        <div className="flex items-center gap-3 pt-0.5 text-xs text-muted-foreground">
          <div className="flex items-center gap-1">
            <Ticket className="h-3.5 w-3.5" />
            <span>{totalTickets} tickets</span>
          </div>
          <div className="flex items-center gap-1">
            <Users className="h-3.5 w-3.5" />
            <span>{totalMembers} members</span>
          </div>
        </div>
      </Link>
    </Card>
  );
}
