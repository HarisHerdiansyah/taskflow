import { Loader2 } from "lucide-react";
import { cn } from "@/lib/utils";

interface LoadingOverlayProps {
  show: boolean;
  label?: string;
  className?: string;
  spinnerClassName?: string;
}

/**
 * Container-scoped loading overlay.
 * Place inside a positioned container (`relative`, `sticky`, etc.).
 */
export function LoadingOverlay({
  show,
  label,
  className,
  spinnerClassName,
}: LoadingOverlayProps) {
  if (!show) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      aria-busy="true"
      className={cn(
        "absolute inset-0 z-10 flex flex-col items-center justify-center gap-2 rounded-[inherit] bg-background/60 backdrop-blur-[1px]",
        className,
      )}
    >
      <Loader2
        className={cn("h-5 w-5 animate-spin text-muted-foreground", spinnerClassName)}
      />
      {label ? (
        <span className="text-xs font-medium text-muted-foreground">
          {label}
        </span>
      ) : (
        <span className="sr-only">Loading...</span>
      )}
    </div>
  );
}
