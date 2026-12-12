import { AuthProvider } from "@/components/auth";
import { Navbar } from "@/components/dashboard";

export default function layout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <AuthProvider>
      <div className="flex min-h-screen flex-col">
        <Navbar />
        {children}
      </div>
    </AuthProvider>
  );
}
