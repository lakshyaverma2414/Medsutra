import { useEffect, useRef } from "react";

const DEFAULT_INTERVAL_MS = 5000;
const MAX_BACKOFF_MS = 30000;

export const useApiPolling = (
  callback,
  { enabled = true, intervalMs = DEFAULT_INTERVAL_MS } = {},
) => {
  const callbackRef = useRef(callback);

  useEffect(() => {
    callbackRef.current = callback;
  }, [callback]);

  useEffect(() => {
    if (!enabled) return undefined;

    let cancelled = false;
    let inFlight = false;
    let timerId = null;
    let failures = 0;

    const clearTimer = () => {
      if (timerId !== null) {
        window.clearTimeout(timerId);
        timerId = null;
      }
    };

    const nextDelay = () =>
      failures === 0
        ? intervalMs
        : Math.min(intervalMs * 2 ** failures, MAX_BACKOFF_MS);

    const scheduleNext = () => {
      if (cancelled || document.hidden) return;
      clearTimer();
      timerId = window.setTimeout(runPoll, nextDelay());
    };

    const runPoll = async () => {
      if (cancelled || inFlight || document.hidden) return;
      inFlight = true;
      try {
        await callbackRef.current();
        failures = 0;
      } catch {
        failures = Math.min(failures + 1, 4);
      } finally {
        inFlight = false;
        scheduleNext();
      }
    };

    const onVisibilityChange = () => {
      if (document.hidden) {
        clearTimer();
      } else {
        runPoll();
      }
    };

    document.addEventListener("visibilitychange", onVisibilityChange);
    scheduleNext();

    return () => {
      cancelled = true;
      clearTimer();
      document.removeEventListener("visibilitychange", onVisibilityChange);
    };
  }, [enabled, intervalMs]);
};
