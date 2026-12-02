import { afterEach, describe, expect, it, vi } from "vitest";

describe("apiClient — adresse du backend", () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.resetModules();
  });

  it("utilise http://localhost:8081/api par défaut", async () => {
    vi.stubEnv("VITE_API_URL", "");
    vi.resetModules();
    const { default: apiClient } = await import("./client");

    expect(apiClient.defaults.baseURL).toBe("http://localhost:8081/api");
  });

  it("utilise VITE_API_URL quand elle est définie (ex : backend sur un autre port)", async () => {
    vi.stubEnv("VITE_API_URL", "http://localhost:8082/api");
    vi.resetModules();
    const { default: apiClient } = await import("./client");

    expect(apiClient.defaults.baseURL).toBe("http://localhost:8082/api");
  });
});
