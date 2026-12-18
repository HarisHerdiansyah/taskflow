"use client";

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
import { zResendVerificationRequest } from "@/lib/api/generated/zod.gen";
import { resendVerificationMutation } from "@/lib/api/generated/@tanstack/react-query.gen";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";

const resendVerificationSchema = zResendVerificationRequest.extend({
  password: z.string().min(1, { message: "Password is required" }),
});

type ResendVerificationValues = z.infer<typeof resendVerificationSchema>;

interface ResendVerificationFormProps {
  defaultEmail?: string;
  onSuccess?: () => void;
}

export default function ResendVerificationForm({
  defaultEmail = "",
  onSuccess,
}: ResendVerificationFormProps) {
  const form = useForm<ResendVerificationValues>({
    resolver: zodResolver(resendVerificationSchema),
    defaultValues: {
      email: defaultEmail,
      password: "",
    },
  });

  const resendMutate = useMutation({
    ...resendVerificationMutation({ client: apiClient }),
    onSuccess: (data, variables) => {
      toast.success(data?.message ?? "Verification email sent.");
      form.reset({ email: variables.body.email, password: "" });
      onSuccess?.();
    },
    onError: (error, variables) => {
      handleApiFormError(
        error,
        variables.body,
        form.setError,
        "Failed to resend verification email",
      );
    },
  });

  function onSubmit(values: ResendVerificationValues) {
    resendMutate.mutate({ body: values });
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
        <FormField
          control={form.control}
          name="password"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Password</FormLabel>
              <FormControl>
                <Input type="password" placeholder="••••••••" {...field} />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        <Button
          type="submit"
          className="w-full"
          disabled={resendMutate.isPending}
        >
          {resendMutate.isPending ? (
            <>
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              Sending verification...
            </>
          ) : (
            "Resend Verification"
          )}
        </Button>
      </form>
    </Form>
  );
}

