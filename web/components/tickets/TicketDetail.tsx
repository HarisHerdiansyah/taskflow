"use client";

import { useEffect, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { EyeOff, Loader2, Pencil } from "lucide-react";
import { useForm } from "react-hook-form";
import ReactMarkdown from "react-markdown";
import { toast } from "sonner";
import { z } from "zod";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { RichTextEditor } from "@/components/ui/rich-text-editor";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError, isApiConflictError } from "@/lib/api/errors";
import {
  getMyActiveTicketsQueryKey,
  getProjectTicketsQueryKey,
  getTicketDetailQueryKey,
  updateTicketMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";

const FORM_ID = "ticket-detail-form";

const ticketDetailFormSchema = z.object({
  title: z
    .string()
    .trim()
    .min(1, "Title is required")
    .max(255, "Title must not exceed 255 characters"),
  description: z.string().trim().min(1, "Description is required"),
});

type TicketDetailFormValues = z.infer<typeof ticketDetailFormSchema>;

type HistoryEntry = {
  id: string;
  user: string;
  action: string;
  oldValue: string;
  newValue: string;
  createdAt: string;
};

interface TicketDetailProps {
  code: string;
  projectCodePrefix: string;
  title: string;
  description: string;
  history?: HistoryEntry[];
  version: number;
  isVisibleToMember: boolean;
  readOnly?: boolean;
}

export default function TicketDetail({
  code,
  projectCodePrefix,
  title,
  description,
  history = [],
  version,
  isVisibleToMember,
  readOnly = false,
}: TicketDetailProps) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState("details");
  const [onEdit, setOnEdit] = useState(false);

  const form = useForm<TicketDetailFormValues>({
    resolver: zodResolver(ticketDetailFormSchema),
    defaultValues: {
      title,
      description,
    },
  });

  useEffect(() => {
    if (!onEdit) {
      form.reset({ title, description });
    }
  }, [title, description, onEdit, form]);

  const updateMutate = useMutation({
    ...updateTicketMutation({ client: apiClient }),
    onSuccess: async (res) => {
      const detailKey = getTicketDetailQueryKey({
        client: apiClient,
        path: { ticketCode: code },
      });
      if (res?.data) {
        queryClient.setQueryData(detailKey, res);
      } else {
        await queryClient.invalidateQueries({ queryKey: detailKey });
      }
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: getProjectTicketsQueryKey({
            client: apiClient,
            path: { codePrefix: projectCodePrefix },
          }),
        }),
        queryClient.invalidateQueries({
          queryKey: getMyActiveTicketsQueryKey({ client: apiClient }),
        }),
      ]);
      toast.success(res?.message ?? "Ticket updated.");
      setOnEdit(false);
    },
    onError: async (error) => {
      handleApiFormError(
        error,
        form.getValues(),
        form.setError,
        "Failed to update ticket.",
      );
      if (isApiConflictError(error)) {
        await Promise.all([
          queryClient.invalidateQueries({
            queryKey: getTicketDetailQueryKey({
              client: apiClient,
              path: { ticketCode: code },
            }),
          }),
          queryClient.invalidateQueries({
            queryKey: getProjectTicketsQueryKey({
              client: apiClient,
              path: { codePrefix: projectCodePrefix },
            }),
          }),
        ]);
        setOnEdit(false);
      }
    },
  });

  function handleStartEdit() {
    if (readOnly) return;
    form.reset({ title, description });
    setActiveTab("details");
    setOnEdit(true);
  }

  function handleCancel() {
    form.reset({ title, description });
    setOnEdit(false);
  }

  function onSubmit(values: TicketDetailFormValues) {
    if (readOnly) return;
    const payload: { title?: string; description?: string } = {};
    if (values.title !== title.trim()) {
      payload.title = values.title;
    }
    if (values.description !== description.trim()) {
      payload.description = values.description;
    }
    if (Object.keys(payload).length === 0) {
      setOnEdit(false);
      return;
    }

    updateMutate.mutate({
      path: { ticketCode: code },
      body: { ...payload, version },
    });
  }

  return (
    <Card className="col-span-2">
      <CardContent className="space-y-6">
        <Tabs value={activeTab} onValueChange={setActiveTab}>
          <div className="flex items-center justify-between">
            <TabsList>
              <TabsTrigger value="details">Details</TabsTrigger>
              <TabsTrigger value="history">History</TabsTrigger>
            </TabsList>

            {activeTab === "details" && !readOnly && (
              <div className="flex items-center gap-2">
                {onEdit ? (
                  <>
                    <Button
                      type="button"
                      size="sm"
                      variant="secondary"
                      disabled={updateMutate.isPending}
                      onClick={handleCancel}
                    >
                      Cancel
                    </Button>
                    <Button
                      type="submit"
                      form={FORM_ID}
                      size="sm"
                      disabled={
                        !form.formState.isDirty || updateMutate.isPending
                      }
                    >
                      {updateMutate.isPending ? (
                        <>
                          <Loader2 className="h-4 w-4 animate-spin" />
                          Saving...
                        </>
                      ) : (
                        "Save Changes"
                      )}
                    </Button>
                  </>
                ) : (
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={handleStartEdit}
                  >
                    <Pencil />
                    <span>Edit</span>
                  </Button>
                )}
              </div>
            )}
          </div>

          <TabsContent value="details" className="space-y-4 pt-4">
            {onEdit ? (
              <Form {...form}>
                <form
                  id={FORM_ID}
                  onSubmit={form.handleSubmit(onSubmit)}
                  className="space-y-4"
                >
                  <FormField
                    control={form.control}
                    name="title"
                    render={({ field }) => (
                      <FormItem>
                        <FormLabel>Title ({code})</FormLabel>
                        <FormControl>
                          <Input
                            placeholder="Enter ticket title"
                            disabled={updateMutate.isPending}
                            {...field}
                          />
                        </FormControl>
                        <FormMessage />
                      </FormItem>
                    )}
                  />

                  <FormField
                    control={form.control}
                    name="description"
                    render={({ field }) => (
                      <FormItem>
                        <FormLabel>Description</FormLabel>
                        <FormControl>
                          <RichTextEditor
                            placeholder="Describe the ticket in detail"
                            value={field.value}
                            onChange={field.onChange}
                            onBlur={field.onBlur}
                            disabled={updateMutate.isPending}
                          />
                        </FormControl>
                        <FormMessage />
                      </FormItem>
                    )}
                  />
                </form>
              </Form>
            ) : (
              <>
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-2xl font-semibold">
                    [{code}] {title}
                  </h2>
                  {!isVisibleToMember && (
                    <Badge variant="secondary" className="gap-1 text-xs">
                      <EyeOff className="h-3 w-3" />
                      Hidden from members
                    </Badge>
                  )}
                </div>

                <div className="tiptap text-sm">
                  <ReactMarkdown>{description}</ReactMarkdown>
                </div>
              </>
            )}
          </TabsContent>

          <TabsContent value="history" className="space-y-4 pt-4">
            <h2 className="text-2xl font-semibold">
              [{code}] {title}
            </h2>

            {history.length === 0 ? (
              <p className="text-sm text-muted-foreground">No history yet.</p>
            ) : (
              <ul className="space-y-3">
                {history.map((h) => (
                  <li key={h.id} className="text-sm border-b pb-2">
                    <span className="font-medium">{h.user}</span>{" "}
                    <span className="text-muted-foreground">
                      {h.action.toLowerCase().replaceAll("_", " ")}:
                    </span>{" "}
                    {h.oldValue} → {h.newValue}
                    <div className="text-xs text-muted-foreground">
                      {new Date(h.createdAt).toLocaleString()}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </TabsContent>
        </Tabs>
      </CardContent>
    </Card>
  );
}
