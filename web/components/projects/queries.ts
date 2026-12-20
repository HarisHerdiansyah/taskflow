import { apiClient } from "@/lib/api/client";
import { getProjectInfoOptions } from "@/lib/api/generated/@tanstack/react-query.gen";

const PROJECT_INFO_STALE_TIME_MS = 5 * 60 * 1000;
const PROJECT_INFO_GC_TIME_MS = 30 * 60 * 1000;

/**
 * Shared query options for project metadata with extended caching because
 * project info changes infrequently and is explicitly invalidated on mutations.
 */
export function projectInfoQueryOptions(codePrefix: string) {
  return {
    ...getProjectInfoOptions({ client: apiClient, path: { codePrefix } }),
    staleTime: PROJECT_INFO_STALE_TIME_MS,
    gcTime: PROJECT_INFO_GC_TIME_MS,
  };
}
