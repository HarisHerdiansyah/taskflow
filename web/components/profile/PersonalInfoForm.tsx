"use client";

import { useEffect } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import {
  Form,
  FormControl,
  FormDescription,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { apiClient } from "@/lib/api/client";
import { handleApiFormError } from "@/lib/api/errors";
import type { UserProfileResponse } from "@/lib/api/generated";
import {
  getCurrentUserProfileQueryKey,
  updateProfileMutation,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { zUpdateProfileRequest } from "@/lib/api/generated/zod.gen";

const updateProfileSchema = zUpdateProfileRequest.extend({
  firstName: z
    .string()
    .trim()
    .min(3, { message: "First name must be at least 3 characters" })
    .max(100),
  lastName: z
    .string()
    .trim()
    .min(3, { message: "Last name must be at least 3 characters" })
    .max(100),
  username: z
    .string()
    .trim()
    .min(8, { message: "Username must be at least 8 characters" })
    .max(100),
});

type PersonalInfoValues = z.infer<typeof updateProfileSchema>;

interface PersonalInfoFormProps {
  user: UserProfileResponse | null;
}

export default function PersonalInfoForm({ user }: PersonalInfoFormProps) {
  const queryClient = useQueryClient();

  const form = useForm<PersonalInfoValues>({
    resolver: zodResolver(updateProfileSchema),
    defaultValues: {
      firstName: user?.firstName ?? "",
      lastName: user?.lastName ?? "",
      username: user?.username ?? "",
    },
  });

  useEffect(() => {
    if (user) {
      form.reset({
        firstName: user.firstName,
        lastName: user.lastName,
        username: user.username,
      });
    }
  }, [user, form]);

  const updateMutate = useMutation({
    ...updateProfileMutation({ client: apiClient }),
    onSuccess: async (data) => {
      await queryClient.invalidateQueries({
        queryKey: getCurrentUserProfileQueryKey({ client: apiClient }),
      });
      toast.success(data?.message ?? "Profile updated.");
    },
    onError: (error, variables) => {
      handleApiFormError(
        error,
        variables.body,
        form.setError,
        "Failed to update profile",
      );
    },
  });

  function onSubmit(values: PersonalInfoValues) {
    updateMutate.mutate({ body: values });
  }

  return (
    <Card>
      <CardContent className="pt-6">
        <Form {...form}>
          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-6">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <FormField
                control={form.control}
                name="firstName"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>First Name</FormLabel>
                    <FormControl>
                      <Input placeholder="John" {...field} />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
              <FormField
                control={form.control}
                name="lastName"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Last Name</FormLabel>
                    <FormControl>
                      <Input placeholder="Doe" {...field} />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>

            <FormField
              control={form.control}
              name="username"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Username</FormLabel>
                  <FormControl>
                    <Input placeholder="johnnydev" {...field} />
                  </FormControl>
                  <FormDescription>
                    Your unique handle used across Taskflow.
                  </FormDescription>
                  <FormMessage />
                </FormItem>
              )}
            />

            <div className="space-y-2">
              <Label htmlFor="profile-email">Email</Label>
              <Input
                id="profile-email"
                value={user?.email ?? ""}
                disabled
                readOnly
              />
              <p className="text-[0.8rem] text-muted-foreground">
                Verified account email cannot be changed here.
              </p>
            </div>

            <div className="flex justify-end">
              <Button
                type="submit"
                disabled={updateMutate.isPending || !user}
              >
                {updateMutate.isPending ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Saving...
                  </>
                ) : (
                  "Save Changes"
                )}
              </Button>
            </div>
          </form>
        </Form>
      </CardContent>
    </Card>
  );
}
