import { defineConfig } from "vitest/config";
import solidPlugin from "vite-plugin-solid";

const apiOrigin = process.env.MERKHET_API_ORIGIN ?? "http://localhost:8080";

export default defineConfig({
  plugins: [solidPlugin()],
  server: {
    proxy: {
      "/api": {
        target: apiOrigin,
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: "jsdom",
    environmentOptions: {
      jsdom: {
        url: "http://localhost:3000",
      },
    },
    setupFiles: ["./src/test/setup.ts"],
  },
});
