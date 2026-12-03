import { createClient, createConfig } from "./generated/client";
import { client as defaultClient } from "./generated/client.gen";
import type { ClientOptions } from "./generated/types.gen";

const baseUrl = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

defaultClient.setConfig({ baseUrl });

export const apiClient = createClient(
  createConfig<ClientOptions>({
    baseUrl,
  })
);

