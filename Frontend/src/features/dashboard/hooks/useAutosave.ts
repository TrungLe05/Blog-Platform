import { useCallback, useEffect, useRef, useState } from "react";

export type AutosaveState = "idle" | "pending" | "saving" | "saved" | "error";

/**
 * Debounced save of `value` (a serialised snapshot). Calls `save` `delay` ms after the last
 * change, never twice at once, and skips values already saved. `markSaved` sets the baseline,
 * e.g. right after a story is loaded from the server, so loading alone does not trigger a save.
 * `save` may return the snapshot that is now on the server when saving changed the value itself
 * (pasted images replaced by their uploaded URLs), so that change does not trigger another save.
 */
export function useAutosave({
  value,
  enabled,
  save,
  delay = 3000,
}: {
  value: string;
  enabled: boolean;
  save: () => Promise<string | void>;
  delay?: number;
}) {
  const [status, setStatus] = useState<"idle" | "saving" | "saved" | "error">("idle");
  const [savedAt, setSavedAt] = useState<Date | null>(null);
  // Kept as state for rendering ("pending") and as a ref for the async save loop.
  const [savedValue, setSavedValue] = useState<string | null>(null);
  const lastSaved = useRef<string | null>(null);
  const inFlight = useRef(false);
  const saveRef = useRef(save);
  const valueRef = useRef(value);
  const runRef = useRef<() => Promise<void>>(async () => {});

  useEffect(() => {
    saveRef.current = save;
    valueRef.current = value;
  });

  const markSaved = useCallback((v: string) => {
    lastSaved.current = v;
    setSavedValue(v);
  }, []);

  const run = useCallback(async () => {
    if (inFlight.current) return;
    const snapshot = valueRef.current;
    if (snapshot === lastSaved.current) return;
    inFlight.current = true;
    setStatus("saving");
    try {
      const savedAs = await saveRef.current();
      const done = typeof savedAs === "string" ? savedAs : snapshot;
      lastSaved.current = done;
      setSavedValue(done);
      setSavedAt(new Date());
      setStatus("saved");
      inFlight.current = false;
      // Edits made while this save was in flight: their own timer found us busy, so save them now.
      if (valueRef.current !== snapshot && valueRef.current !== done) setTimeout(() => void runRef.current(), 500);
    } catch {
      inFlight.current = false;
      setStatus("error");
    }
  }, []);

  useEffect(() => {
    runRef.current = run;
  }, [run]);

  useEffect(() => {
    if (!enabled || value === lastSaved.current) return;
    const t = setTimeout(() => void run(), delay);
    return () => clearTimeout(t);
  }, [value, enabled, delay, run]);

  const state: AutosaveState =
    status === "saving" || status === "error"
      ? status
      : enabled && value !== savedValue
        ? "pending"
        : status;

  return { state, savedAt, markSaved, flush: run };
}
