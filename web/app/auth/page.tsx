"use client";

import { Suspense, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { LoginForm, RegisterForm } from "@/components/auth";

function AuthTabs() {
  const router = useRouter();
  const params = useSearchParams();
  const token = params.get("token");
  const email = params.get("email") ?? "";
  const [activeTab, setActiveTab] = useState<string>(
    params.get("tab") === "register" ? "register" : "login"
  );
  // Invitation flow: redirect back to invitation confirmation after login/register
  const redirectTo = token ? `/invitations/${token}` : "/dashboard";

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 py-12 dark:bg-slate-900">
      <div className="w-full max-w-md px-4">
        <Tabs value={activeTab} onValueChange={setActiveTab} className="w-full">
          <TabsList className="grid w-full grid-cols-2">
            <TabsTrigger value="login">Login</TabsTrigger>
            <TabsTrigger value="register">Register</TabsTrigger>
          </TabsList>
          <TabsContent value="login">
            <LoginForm
              onSuccess={() => {}}
              defaultEmail={email}
              redirectTo={redirectTo}
            />
          </TabsContent>
          <TabsContent value="register">
            <RegisterForm
              defaultEmail={email}
              onSuccess={() =>
                token ? router.push(redirectTo) : setActiveTab("login")
              }
            />
          </TabsContent>
        </Tabs>
      </div>
    </div>
  );
}

export default function AuthPage() {
  return (
    <Suspense>
      <AuthTabs />
    </Suspense>
  );
}
