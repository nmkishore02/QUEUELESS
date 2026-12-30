import { useEffect, useRef } from 'react';

/**
 * Calls `callback` immediately and then every `intervalMs`, waiting for each
 * call to finish before scheduling the next (so slow responses never pile up).
 * Skips ticks while the browser tab is hidden, and stops when the component
 * unmounts: the cleanup function returned from useEffect does that.
 */
export default function usePolling(callback, intervalMs) {
  const savedCallback = useRef(callback);

  // Always call the latest callback without restarting the timer.
  useEffect(() => {
    savedCallback.current = callback;
  }, [callback]);

  useEffect(() => {
    let stopped = false;
    let timer;

    async function tick() {
      if (!document.hidden) {
        await savedCallback.current();
      }
      if (!stopped) {
        timer = setTimeout(tick, intervalMs);
      }
    }
    tick();

    return () => {
      stopped = true;
      clearTimeout(timer);
    };
  }, [intervalMs]);
}
