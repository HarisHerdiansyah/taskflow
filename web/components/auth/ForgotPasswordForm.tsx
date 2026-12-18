"use client";

import { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { zForgotPasswordRequest } from "@/lib/api/generated/zod.gen";
import { forgotPasswordMutation } from "@/lib/api/generated/@tanstack/react-query.gen";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";

type ForgotPasswordValues = z.infer<typeof zForgotPasswordRequest>;

export default function ForgotPasswordForm() {
  const [sentEmail, setSentEmail] = useState<string | null>(null);

  const form = useForm<ForgotPasswordValues>({
    resolver: zodResolver(zForgotPasswordRequest),
    defaultValues: {
      email: "",
    },
  });

  const forgotMutate = useMutation({
    ...forgotPasswordMutation({ client: apiClient }),
    onSuccess: (data, variables) => {
      toast.success(
        data?.message ??
          "If the email is registered, a password reset link has been sent.",
      );
      setSentEmail(variables.body.email);
    },
    onError: (error, variables) => {
      handleApiFormError(
        error,
        variables.body,
        form.setError,
        "Failed to request password reset",
      );
    },
  });

  function onSubmit(values: ForgotPasswordValues) {
    forgotMutate.mutate({ body: values });
  }

  if (sentEmail) {
    return (
      <div className="space-y-4">
        <p className="text-sm text-muted-foreground">
          If <b>{sentEmail}</b> is registered, a password reset link has been
          sent to that inbox.
        </p>
        <Button
          type="button"
          variant="outline"
          className="w-full"
          onClick={() => {
            setSentEmail(null);
            form.reset({ email: sentEmail });
          }}
        >
          Send Another Link
        </Button>
      </div>
    );
  }

  return (
    <Form {...form}>
      <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4">
        <FormField
          control={form.control}
          name="email"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Email</FormLabel>
              <FormControl>
                <Input
                  type="email"
                  placeholder="example@example.com"
                  {...field}
                />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        <Button
          type="submit"
          className="w-full"
          disabled={forgotMutate.isPending}
        >
          {forgotMutate.isPending ? (
            <>
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              Sending reset link...
            </>
          ) : (
            "Send Reset Link"
          )}
        </Button>
      </form>
    </Form>
  );
}

