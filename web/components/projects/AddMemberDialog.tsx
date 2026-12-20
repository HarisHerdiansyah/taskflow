"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2, Plus } from "lucide-react";
import { toast } from "sonner";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";
import {
  getProjectInvitationsQueryKey,
  inviteProjectMemberMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { zCreateInvitationRequest } from "@/lib/api/generated/zod.gen";

type CreateInvitationFormValues = z.infer<typeof zCreateInvitationRequest>;

interface AddMemberDialogProps {
  codePrefix: string;
  disabled?: boolean;
}

export default function AddMemberDialog({
  codePrefix,
  disabled = false,
}: AddMemberDialogProps) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const form = useForm<CreateInvitationFormValues>({
    resolver: zodResolver(zCreateInvitationRequest),
    defaultValues: {
      email: "",
    },
  });

  function handleOpenChange(nextOpen: boolean) {
    setOpen(nextOpen);
    if (!nextOpen) {
      form.reset();
    }
  }

  const sendInvitationMutate = useMutation({
    ...inviteProjectMemberMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await queryClient.invalidateQueries({
        queryKey: getProjectInvitationsQueryKey({
          client: apiClient,
          path: { codePrefix },
        }),
      });
      toast.success(data?.message ?? "Invitation sent.");
      handleOpenChange(false);
    },
    onError: (error, variables) => {
      handleApiFormError(
        error,
        variables.body,
        form.setError,
        "Failed to send invitation.",
      );
    },
  });

  function onSubmit(values: CreateInvitationFormValues) {
    if (disabled || sendInvitationMutate.isPending) return;
    sendInvitationMutate.mutate({
      body: values,
      path: { codePrefix },
    });
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger asChild>
        <Button className="cursor-pointer" disabled={disabled}>
          <Plus />
          Invite Member
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="font-semibold">Invite Member</DialogTitle>
        </DialogHeader>
        <Form {...form}>
          <form
            className="space-y-4 my-10"
            onSubmit={form.handleSubmit(onSubmit)}
          >
            <FormField
              control={form.control}
              name="email"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Email</FormLabel>
                  <FormControl>
                    <Input
                      placeholder="awesome@email.com"
                      disabled={sendInvitationMutate.isPending}
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            <div className="flex justify-end w-full">
              <Button
                type="submit"
                disabled={disabled || sendInvitationMutate.isPending}
              >
                {sendInvitationMutate.isPending ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Sending...
                  </>
                ) : (
                  "Send Invitation"
                )}
              </Button>
            </div>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
