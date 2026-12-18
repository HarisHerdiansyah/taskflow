"use client";

import { useCallback, useEffect, useState } from "react";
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
import {
  getCurrentUserProfile,
  type ApiResponseVoid,
  type UserProfileResponse,
} from "@/lib/api/generated";

export default function ProfilePage() {
  const [user, setUser] = useState<UserProfileResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const fetchProfile = useCallback(async () => {
    try {
      const { data, error } = await getCurrentUserProfile({
        client: apiClient,
      });

      if (error) {
        const apiError = error as Partial<ApiResponseVoid> | undefined;
        toast.error(apiError?.message ?? "Failed to load profile.");
        return;
      }

      if (data?.data) {
        setUser(data.data);
      }
    } catch {
      toast.error("Unable to reach the server. Please try again.");
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchProfile();
  }, [fetchProfile]);

  if (isLoading) {
    return (
      <div className="flex justify-center py-16">
        <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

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
          <PersonalInfoForm user={user} onUpdated={setUser} />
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
