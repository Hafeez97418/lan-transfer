(() => {
  'use strict';

  const rows = [...document.querySelectorAll('.download-row')];
  const search = document.getElementById('download-search');
  const count = document.getElementById('download-count');
  const noMatch = document.getElementById('no-match');
  const list = document.getElementById('download-list');
  const UNITS = ['B', 'KB', 'MB', 'GB', 'TB'];

  function formatBytes(bytes) {
    const n = Number(bytes);
    if (!Number.isFinite(n) || n < 0) return '—';
    let value = n;
    let i = 0;
    while (value >= 1024 && i < UNITS.length - 1) {
      value /= 1024;
      i++;
    }
    return i === 0 ? `${n} B` : `${value.toFixed(value < 10 ? 1 : 0)} ${UNITS[i]}`;
  }

  // Server renders "<bytes> bytes" as a fallback; replace it with a readable size.
  rows.forEach(row => {
    const sizeNode = row.querySelector('.download-size');
    if (sizeNode && row.dataset.bytes !== undefined) sizeNode.textContent = formatBytes(row.dataset.bytes);
  });

  function applyFilter() {
    const query = (search?.value || '').trim().toLowerCase();
    let shown = 0;
    rows.forEach(row => {
      const match = !query || (row.dataset.name || '').toLowerCase().includes(query);
      row.hidden = !match;
      if (match) shown++;
    });
    if (count) count.textContent = `${shown} of ${rows.length} ${rows.length === 1 ? 'file' : 'files'}`;
    if (noMatch && list) {
      noMatch.hidden = shown > 0;
      list.hidden = shown === 0;
    }
  }

  search?.addEventListener('input', applyFilter);
  applyFilter();
})();
