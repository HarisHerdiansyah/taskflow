"use client";

import { useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Separator } from "@/components/ui/separator";
import {
  ProfileHeader,
  PersonalInfoForm,
  ChangePasswordForm,
  ActiveSessions,
} from "@/components/profile";
import { apiClient } from "@/lib/api/client";
import { getApiErrorMessage } from "@/lib/api/errors";
import { getCurrentUserProfileOptions } from "@/lib/api/generated/@tanstack/react-query.gen";

export default function ProfilePage() {
  const { data, isPending, isError, error } = useQuery(
    getCurrentUserProfileOptions({ client: apiClient }),
  );

  useEffect(() => {
    if (isError) {
      toast.error(getApiErrorMessage(error, "Failed to load profile."));
    }
  }, [isError, error]);

  if (isPending) {
    return (
      <div className="flex justify-center py-16">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  const user = data?.data ?? null;

  return (
    <div className="container max-w-4xl py-10 mx-auto px-4">
      <ProfileHeader user={user} />
      <div className="mt-10 space-y-8">
        <div>
          <h2 className="text-xl font-semibold">Personal Information</h2>
          <p className="text-sm text-muted-foreground">
            Update your personal details here.
          </p>
          <Separator className="my-4" />
          <PersonalInfoForm user={user} />
        </div>

        <div>
          <h2 className="text-xl font-semibold">Security</h2>
          <p className="text-sm text-muted-foreground">
            Update your password here.
          </p>
          <Separator className="my-4" />
          <ChangePasswordForm />
        </div>

        <div>
          <h2 className="text-xl font-semibold">Active Sessions</h2>
          <p className="text-sm text-muted-foreground">
            Devices currently logged in. Revoke any unrecognized sessions.
          </p>
          <Separator className="my-4" />
          <ActiveSessions />
        </div>
      </div>
    </div>
  );
}
