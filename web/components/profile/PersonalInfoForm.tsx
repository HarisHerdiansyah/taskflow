"use client";

import { useEffect, useState } from "react";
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
import {
  updateProfile,
  type UserProfileResponse,
} from "@/lib/api/generated";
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
  onUpdated: (user: UserProfileResponse) => void;
}

export default function PersonalInfoForm({
  user,
  onUpdated,
}: PersonalInfoFormProps) {
  const [isLoading, setIsLoading] = useState(false);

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

  async function onSubmit(values: PersonalInfoValues) {
    setIsLoading(true);

    try {
      const { data, error } = await updateProfile({
        client: apiClient,
        body: values,
      });

      if (error) {
        handleApiFormError(
          error,
          values,
          form.setError,
          "Failed to update profile",
        );
        return;
      }

      if (data?.data) {
        onUpdated(data.data);
      }

      toast.success(data?.message ?? "Profile updated.");
    } catch {
      toast.error("Unable to reach the server. Please try again.");
    } finally {
      setIsLoading(false);
    }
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
              <Button type="submit" disabled={isLoading || !user}>
                {isLoading ? (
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
