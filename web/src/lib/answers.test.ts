import { describe, expect, it } from "vitest";
import { ANSWER_STYLES, ordinal } from "./answers";

describe("ordinal", () => {
  it.each([
    [1, "1st"], [2, "2nd"], [3, "3rd"], [4, "4th"], [11, "11th"], [12, "12th"], [13, "13th"],
    [21, "21st"], [22, "22nd"], [101, "101st"], [111, "111th"],
  ])("%i -> %s", (n, expected) => expect(ordinal(n)).toBe(expected));
});

describe("answer styles", () => {
  it("has four distinct slots", () => {
    expect(ANSWER_STYLES.map((s) => s.letter)).toEqual(["A", "B", "C", "D"]);
    expect(new Set(ANSWER_STYLES.map((s) => s.hex)).size).toBe(4);
  });
});
