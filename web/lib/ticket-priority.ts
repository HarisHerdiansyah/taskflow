import {
  ChevronDown,
  ChevronsUp,
  ChevronUp,
  Minus,
  type LucideIcon,
} from "lucide-react";
import type { TicketInfoResponse } from "./api/generated";

export type TicketPriority = TicketInfoResponse["priority"];

export const PRIORITY_OPTIONS = [
  "critical",
  "high",
  "medium",
  "low",
] as const satisfies readonly TicketPriority[];

export type PrioritySortDirection = "desc" | "asc";

export const PRIORITY_WEIGHT: Record<TicketPriority, number> = {
  critical: 4,
  high: 3,
  medium: 2,
  low: 1,
};

/** Sorts tickets by priority (`desc` = critical → low, `asc` = low → critical) without mutating input. */
export function sortTicketsByPriority<T extends { priority: TicketPriority }>(
  tickets: readonly T[],
  direction: PrioritySortDirection,
): T[] {
  return [...tickets].sort((a, b) => {
    const diff = PRIORITY_WEIGHT[a.priority] - PRIORITY_WEIGHT[b.priority];
    return direction === "desc" ? -diff : diff;
  });
}

export const PRIORITY_META: Record<
  TicketPriority,
  { label: string; icon: LucideIcon; colorClass: string }
> = {
  critical: {
    label: "Critical",
    icon: ChevronsUp,
    colorClass: "text-red-500",
  },
  high: {
    label: "High",
    icon: ChevronUp,
    colorClass: "text-orange-500",
  },
  medium: {
    label: "Medium",
    icon: Minus,
    colorClass: "text-yellow-500",
  },
  low: {
    label: "Low",
    icon: ChevronDown,
    colorClass: "text-blue-500",
  },
};

export const DEFAULT_STATUS_COLOR = "#64748B";
