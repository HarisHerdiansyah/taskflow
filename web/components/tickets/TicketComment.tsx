"use client";

import type { ReactNode } from "react";
import { useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormMessage,
} from "@/components/ui/form";
import { formatDistanceToNow } from "date-fns";
import { Loader2, SendHorizonal } from "lucide-react";
import {
  createMarkupSerializer,
  Mention,
  MentionsInput,
} from "react-mentions-ts";
import { apiClient, getCurrentUser } from "@/lib/api/client";
import { getApiErrorMessage, handleApiFormError } from "@/lib/api/errors";
import type { ProjectMemberResponse } from "@/lib/api/generated";
import {
  createTicketCommentMutation,
  getTicketCommentsOptions,
  getTicketCommentsQueryKey,
  updateTicketCommentMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { processComments, type ProcessedComment } from "@/lib/utils";

const commentMentionMarkup = createMarkupSerializer("@[__display__](__id__)");

function renderCommentContent(content: string): ReactNode[] {
  const matches = commentMentionMarkup.findAll(content);
  const parts: ReactNode[] = [];
  let cursor = 0;

  for (const match of matches) {
    if (match.index < cursor) continue;

    parts.push(content.slice(cursor, match.index));
    parts.push(
      <span
        key={`mention-${match.index}`}
        className="rounded bg-primary/10 px-1 font-medium text-primary"
      >
        @{match.display ?? match.id}
      </span>,
    );
    cursor = match.index + match.markup.length;
  }

  parts.push(content.slice(cursor));
  return parts;
}

const commentFormSchema = z.object({
  comment: z.string().trim().min(1, "Comment cannot be empty."),
});

type CommentFormValues = z.infer<typeof commentFormSchema>;

interface TicketCommentsProps {
  ticketCode: string;
  members: ProjectMemberResponse[];
  readOnly?: boolean;
}

export default function TicketComments({
  ticketCode,
  members,
  readOnly = false,
}: TicketCommentsProps) {
  const queryClient = useQueryClient();
  const currentUser = getCurrentUser();
  const [isEdit, setIsEdit] = useState(false);
  const [editingCommentId, setEditingCommentId] = useState<string | null>(null);
  const form = useForm<CommentFormValues>({
    resolver: zodResolver(commentFormSchema),
    defaultValues: { comment: "" },
    mode: "onChange",
  });
  const commentsQuery = useQuery(
    getTicketCommentsOptions({
      client: apiClient,
      path: { ticketCode },
    }),
  );
  const comments = commentsQuery.data?.data;
  const processedComments: ProcessedComment[] = useMemo(
    () => processComments(comments ?? []),
    [comments],
  );
  const commentsQueryKey = getTicketCommentsQueryKey({
    client: apiClient,
    path: { ticketCode },
  });
  const mentionOptions = useMemo(
    () =>
      members.map((member) => ({
        id: member.userId,
        display: member.userName,
      })),
    [members],
  );
  const createCommentMutation = useMutation({
    ...createTicketCommentMutation({ client: apiClient }),
    onSuccess: async () => {
      form.reset();
      await queryClient.invalidateQueries({ queryKey: commentsQueryKey });
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to post comment.",
      );
    },
  });
  const updateCommentMutation = useMutation({
    ...updateTicketCommentMutation({ client: apiClient }),
    onSuccess: async () => {
      form.reset();
      setIsEdit(false);
      setEditingCommentId(null);
      await queryClient.invalidateQueries({ queryKey: commentsQueryKey });
    },
    onError: (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to update comment.",
      );
    },
  });
  const isCommentMutationPending =
    createCommentMutation.isPending || updateCommentMutation.isPending;

  const onSubmit = (values: CommentFormValues) => {
    if (isEdit) {
      if (!editingCommentId) {
        form.setError("comment", {
          message: "Select a comment to edit first.",
        });
        return;
      }

      updateCommentMutation.mutate({
        client: apiClient,
        path: { ticketCode, commentId: editingCommentId },
        body: { comment: values.comment },
      });
      return;
    }

    createCommentMutation.mutate({
      client: apiClient,
      path: { ticketCode },
      body: { comment: values.comment },
    });
  };

  const startEditingComment = (commentId: string, content: string) => {
    setEditingCommentId(commentId);
    setIsEdit(true);
    form.setValue("comment", content, {
      shouldDirty: true,
      shouldValidate: true,
    });
  };

  const cancelEditingComment = () => {
    setIsEdit(false);
    setEditingCommentId(null);
    form.reset();
  };

  return (
    <Card className="col-span-2">
      <CardHeader>
        <CardTitle>Comments</CardTitle>
      </CardHeader>
      <CardContent>
        <div className="space-y-6">
          <div className="max-h-[200px] overflow-auto space-y-3">
            {commentsQuery.isPending ? (
              <div className="flex justify-center py-4">
                <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
              </div>
            ) : commentsQuery.isError ? (
              <p className="py-2 text-sm text-destructive">
                {getApiErrorMessage(
                  commentsQuery.error,
                  "Failed to load comments.",
                )}
              </p>
            ) : processedComments.length === 0 ? (
              <p className="py-2 text-sm text-muted-foreground">
                No comments yet.
              </p>
            ) : (
              processedComments.map((comment) => (
                <div key={comment.id} className="relative flex gap-3">
                  <Avatar className="h-10 w-10">
                    <AvatarFallback>
                      {comment.senderName.charAt(0).toUpperCase()}
                    </AvatarFallback>
                  </Avatar>
                  <div className="flex-1 space-y-1">
                    <div className="flex items-center gap-2">
                      <span className="font-medium text-sm">
                        {comment.senderName}
                      </span>
                      <span className="text-xs text-muted-foreground">
                        Updated {formatDistanceToNow(new Date(comment.updatedAt), {
                          addSuffix: true,
                        })}
                        {comment.isEdited && " (edited)"}
                      </span>
                    </div>
                    {comment.posts.map((post) => (
                      <article key={post.id} className="text-sm">
                        <p className="group">
                          {renderCommentContent(post.content)}
                          {comment.senderId === currentUser?.userId && (
                            <button
                              type="button"
                              className="ml-2 text-xs text-muted-foreground group-hover:underline"
                              disabled={isCommentMutationPending || readOnly}
                              onClick={() =>
                                startEditingComment(post.id, post.content)
                              }
                            >
                              (Edit)
                            </button>
                          )}
                        </p>
                      </article>
                    ))}
                  </div>
                </div>
              ))
            )}
          </div>

          <div className="flex gap-4 pt-4">
            <Avatar className="h-10 w-10">
              <AvatarFallback>{currentUser?.username?.charAt(0).toUpperCase() || "U"}</AvatarFallback>
            </Avatar>
            <Form {...form}>
              <form
                className="flex-1 space-y-2"
                onSubmit={form.handleSubmit(onSubmit)}
              >
                <FormField
                  control={form.control}
                  name="comment"
                  render={({ field }) => (
                    <FormItem>
                      <FormControl>
                        <MentionsInput
                          value={field.value}
                          onMentionsChange={({ value }) => field.onChange(value)}
                          onBlur={field.onBlur}
                          inputRef={field.ref}
                          placeholder="Add a comment..."
                          anchorMode="left"
                          className="w-full"
                          classNames={{
                            control: "relative w-full",
                            highlighter:
                              "box-border min-h-[80px] w-fit overflow-hidden rounded-md border border-transparent px-3 py-2 text-base whitespace-pre-wrap break-words md:text-sm",
                            input:
                              "box-border min-h-[80px] w-full resize-none rounded-md border border-input bg-transparent px-3 py-2 text-base shadow-xs outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-ring/50 focus-visible:ring-[3px] disabled:cursor-not-allowed disabled:opacity-50 md:text-sm",
                            suggestions:
                              "z-50 mt-1 max-h-60 overflow-y-auto rounded-md border bg-white p-1 text-black shadow-md",
                            suggestionItem:
                              "cursor-pointer rounded-sm px-2 py-1.5 text-sm text-black",
                            suggestionItemFocused:
                              "bg-violet-100 text-black",
                            suggestionDisplay: "text-black",
                          }}
                          disabled={readOnly || isCommentMutationPending}
                        >
                          <Mention
                            trigger="@"
                            data={mentionOptions}
                            markup={commentMentionMarkup}
                            appendSpaceOnAdd
                          />
                        </MentionsInput>
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />
                <div className="flex justify-end">
                  {isEdit && (
                    <Button
                      type="button"
                      variant="outline"
                      disabled={isCommentMutationPending}
                      onClick={cancelEditingComment}
                    >
                      Cancel
                    </Button>
                  )}
                  <Button
                    type="submit"
                    disabled={
                      readOnly ||
                      !form.formState.isValid ||
                      isCommentMutationPending
                    }
                  >
                    {isCommentMutationPending
                      ? isEdit
                        ? "Saving..."
                        : "Sending..."
                      : isEdit
                        ? "Save"
                        : "Send"}
                    <SendHorizonal className="h-4 w-4" />
                  </Button>
                  
                </div>
              </form>
            </Form>
          </div>
        </div>
      </CardContent>
    </Card>
  );
}
