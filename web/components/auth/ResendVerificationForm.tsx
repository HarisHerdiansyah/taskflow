"use client";

import { useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Loader2 } from "lucide-react";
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
  const [isLoading, setIsLoading] = useState(false);

  const form = useForm<ResendVerificationValues>({
    resolver: zodResolver(resendVerificationSchema),
    defaultValues: {
      email: defaultEmail,
      password: "",
    },
  });

  async function onSubmit(values: ResendVerificationValues) {
    setIsLoading(true);

    try {
      // TODO: Call resendVerification({ client: apiClient, body: values })
      void values;
      onSuccess?.();
    } finally {
      setIsLoading(false);
    }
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
        <Button type="submit" className="w-full" disabled={isLoading}>
          {isLoading ? (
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

