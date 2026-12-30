import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";
import { endOfDay, startOfDay, parseISO, differenceInMinutes } from "date-fns";
import type { DateRange } from "react-day-picker";
import { CommentResponse } from "@/lib/api/generated/types.gen";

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

export type ProcessedComment = {
  id: string;
  senderId: string;
  senderName: string;
  posts: Pick<CommentResponse, "id" | "content" | "createdAt" | "updatedAt">[];
} & Pick<CommentResponse, "isEdited" | "updatedAt">;

export function processComments(
  rawComments: CommentResponse[],
): ProcessedComment[] {
  const comments: ProcessedComment[] = [];

  for (const [index, comment] of rawComments.entries()) {
    const previous = rawComments[index - 1];
    const lastGroup = comments.at(-1);
    const post = {
      id: comment.id,
      content: comment.content,
      createdAt: comment.createdAt,
      updatedAt: comment.updatedAt,
    };

    if (
      previous &&
      lastGroup &&
      comment.senderName === previous.senderName &&
      differenceInMinutes(
        parseISO(comment.createdAt),
        parseISO(previous.createdAt),
      ) < 5
    ) {
      lastGroup.posts.push(post);
      continue;
    }

    comments.push({
      id: `${comment.senderId ?? comment.senderName}__${comment.id}`,
      senderId: comment.senderId ?? "",
      senderName: comment.senderName,
      isEdited: comment.isEdited,
      updatedAt: comment.updatedAt,
      posts: [post],
    });
  }

  return comments;
}
