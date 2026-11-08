export const TICKET_STATUSES = [
  "TODO",
  "IN_PROGRESS",
  "DONE",
  "IN_REVIEW",
  "REVIEWED",
  "CLOSED",
] as const;

export type TicketStatus = (typeof TICKET_STATUSES)[number];
export type ProjectRole = "MAINTAINER" | "MEMBER";

export const STATUS_LABEL: Record<TicketStatus, string> = {
  TODO: "TO DO",
  IN_PROGRESS: "IN PROGRESS",
  DONE: "DONE",
  IN_REVIEW: "IN REVIEW",
  REVIEWED: "REVIEWED",
  CLOSED: "CLOSED",
};

export const STATUS_COLOR: Record<TicketStatus, string> = {
  TODO: "bg-slate-500",
  IN_PROGRESS: "bg-blue-600",
  DONE: "bg-teal-600",
  IN_REVIEW: "bg-amber-500",
  REVIEWED: "bg-purple-600",
  CLOSED: "bg-emerald-600",
};

const REVISION_FROM: TicketStatus[] = ["DONE", "IN_REVIEW", "REVIEWED"];

/**
 * Transition rules (PROJECT_SPECIFICATION D-02):
 * - Advance one sequential step at a time
 * - Move back only to IN_PROGRESS for revision (from DONE / IN_REVIEW / REVIEWED)
 * - CLOSED is locked; only a MAINTAINER can reopen it to IN_PROGRESS
 */
export function canTransition(
  from: TicketStatus,
  to: TicketStatus,
  role: ProjectRole
): { ok: boolean; reason?: string } {
  if (from === to) return { ok: false };

  if (from === "CLOSED") {
    if (to === "IN_PROGRESS" && role === "MAINTAINER") return { ok: true };
    return {
      ok: false,
      reason:
        "CLOSED tickets are locked. Only MAINTAINERs can reopen them to IN PROGRESS.",
    };
  }

  const fromIdx = TICKET_STATUSES.indexOf(from);
  const toIdx = TICKET_STATUSES.indexOf(to);

  if (toIdx === fromIdx + 1) return { ok: true };
  if (to === "IN_PROGRESS" && REVISION_FROM.includes(from)) return { ok: true };

  return {
    ok: false,
    reason:
      toIdx > fromIdx
        ? "Tickets can only move forward one step at a time."
        : "Tickets can only move backward to IN PROGRESS for revision.",
  };
}

export const PRIORITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"] as const;
export type TicketPriority = (typeof PRIORITIES)[number];

export const PROJECT_STATUSES = ["ACTIVE", "ON_HOLD", "COMPLETED"] as const;
export type ProjectStatus = (typeof PROJECT_STATUSES)[number];
