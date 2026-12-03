/* Theme bootstrap: runs synchronously in <head> so the page never paints in the wrong theme.
   Modes: 'system' (follow the OS, no data-theme attribute), 'light', 'dark'. */
(() => {
  'use strict';
  const KEY = 'lan-theme';
  const MODES = ['system', 'light', 'dark'];

  const readStored = () => {
    try {
      const value = localStorage.getItem(KEY);
      return MODES.includes(value) ? value : 'system';
    } catch {
      return 'system';
    }
  };

  const apply = mode => {
    const root = document.documentElement;
    if (mode === 'light' || mode === 'dark') root.dataset.theme = mode;
    else delete root.dataset.theme;
  };

  apply(readStored());

  window.LanTheme = {
    modes: MODES,
    get: readStored,
    set(mode) {
      if (!MODES.includes(mode)) return;
      try { localStorage.setItem(KEY, mode); } catch { /* storage unavailable: still apply for this page */ }
      apply(mode);
      window.dispatchEvent(new CustomEvent('lan-theme-change', { detail: mode }));
    }
  };
})();
