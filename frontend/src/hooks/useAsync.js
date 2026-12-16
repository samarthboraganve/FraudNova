import { useCallback, useEffect, useRef, useState } from "react";
import { toApiError } from "../api/client";

/**
 * Runs an async function and tracks { data, error, loading }. Re-runs when `deps` change.
 * A response that arrives after a newer request started (or after unmount) is ignored, which prevents flicker and stale screens.
 */
export function useAsync(fn, deps = [], { immediate = true } = {}) {
  const [state, setState] = useState({ data: null, error: null, loading: immediate });
  const latest = useRef(0);
  const fnRef = useRef(fn);
  fnRef.current = fn;

  const run = useCallback(async (...args) => {
    const id = ++latest.current;
    setState((s) => ({ ...s, loading: true, error: null }));
    try {
      const data = await fnRef.current(...args);
      if (id === latest.current) setState({ data, error: null, loading: false });
      return data;
    } catch (e) {
      if (id === latest.current) setState({ data: null, error: toApiError(e), loading: false });
      return undefined;
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => {
    if (immediate) run();
    return () => { latest.current += 1; };
  }, [run, immediate]);

  const setData = useCallback((data) => setState((s) => ({ ...s, data })), []);
  return { ...state, reload: run, setData };
}

export function useDebounce(value, delay = 350) {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const t = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(t);
  }, [value, delay]);
  return debounced;
}
