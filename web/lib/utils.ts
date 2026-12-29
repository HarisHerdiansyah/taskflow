import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";
import { endOfDay, startOfDay } from "date-fns";
import type { DateRange } from "react-day-picker";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

/** Converts a calendar DateRange into ISO-8601 `dueFrom` / `dueTo` query params. */
export function parseDateRange(dueFrom?: string | null, dueTo?: string | null) {
  if (!dueFrom) return undefined;
  const from = new Date(dueFrom);
  if (Number.isNaN(from.getTime())) return undefined;

  const parsedTo = dueTo ? new Date(dueTo) : undefined;
  const to =
    parsedTo && !Number.isNaN(parsedTo.getTime()) ? parsedTo : undefined;
  return { from, to };
}

export function toDueDateQueryParams(range?: DateRange): {
  dueFrom?: string;
  dueTo?: string;
} {
  if (!range?.from) return {};
  return {
    dueFrom: startOfDay(range.from).toISOString(),
    dueTo: endOfDay(range.to ?? range.from).toISOString(),
  };
}
