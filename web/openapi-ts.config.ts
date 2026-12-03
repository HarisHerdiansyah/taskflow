import { defineConfig } from "@hey-api/openapi-ts";

export default defineConfig({
  input: "./lib/api/openapi.json",
  output: "./lib/api/generated",
  plugins: [
    "@hey-api/typescript",
    "@hey-api/sdk",
    {
      name: "zod",
      compatibilityVersion: 3,
    },
  ],
});

