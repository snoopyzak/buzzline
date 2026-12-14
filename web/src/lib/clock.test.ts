import { afterEach, describe, expect, it, vi } from "vitest";
import { serverNow, syncClock } from "./clock";

describe("server clock", () => {
  afterEach(() => vi.useRealTimers());

  it("follows the server even when the phone's clock is off", () => {
    vi.useFakeTimers();
    vi.setSystemTime(1_000_000);
    syncClock(1_005_000); // server is 5 s ahead
    vi.setSystemTime(1_002_000);
    expect(serverNow()).toBe(1_007_000);
  });
});
