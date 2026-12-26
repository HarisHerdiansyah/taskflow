import {
  ChevronDown,
  ChevronsUp,
  ChevronUp,
  Minus,
  type LucideIcon,
} from "lucide-react";
import type { TicketInfoResponse } from "./api/generated";

export type TicketPriority = TicketInfoResponse["priority"];

export const PRIORITY_OPTIONS: readonly TicketPriority[] = [
  "critical",
  "high",
  "medium",
  "low",
];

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
