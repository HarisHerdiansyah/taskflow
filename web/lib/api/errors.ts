import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { toast } from "sonner";
import type { ApiResponseVoid } from "./generated/types.gen";

/**
 * Extracts a user-friendly error message from an API error or network failure.
 */
export function getApiErrorMessage(
  error: unknown,
  fallbackMessage: string,
): string {
  if (error instanceof TypeError) {
    return "Unable to reach the server. Please try again.";
  }

  const apiError = error as Partial<ApiResponseVoid> | undefined;
  return apiError?.message ?? fallbackMessage;
}

/**
 * Returns true when an API error payload represents HTTP 409 Conflict.
 */
export function isApiConflictError(error: unknown): boolean {
  const apiError = error as Partial<ApiResponseVoid> | undefined;
  return apiError?.status === 409;
}

/**
 * Maps backend field validation errors onto React Hook Form fields and displays
 * the response error message in a toast notification.
 */
export function handleApiFormError<TFieldValues extends FieldValues>(
  error: unknown,
  values: TFieldValues,
  setError: UseFormSetError<TFieldValues>,
  fallbackMessage: string,
): void {
  const apiError = error as Partial<ApiResponseVoid> | undefined;

  if (apiError?.errors) {
    for (const [field, message] of Object.entries(apiError.errors)) {
      if (field in values) {
        setError(field as Path<TFieldValues>, { message });
      }
    }
  }

  toast.error(getApiErrorMessage(error, fallbackMessage));
}
