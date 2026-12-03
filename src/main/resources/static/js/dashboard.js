(() => {
  'use strict';

  /* ---------- constants & state ---------- */
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const ACTIVE = ['PENDING', 'IN_PROGRESS'];
  const VIEWS = {
    overview: 'Overview',
    devices: 'Devices',
    send: 'File transfers',
    history: 'Transfer history',
    settings: 'Settings'
  };
  const LABELS = {
    PENDING: 'Queued',
    IN_PROGRESS: 'In progress',
    COMPLETED: 'Completed',
    FAILED: 'Failed',
    CANCELLED: 'Cancelled'
  };
  const IPV4 = /^(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}$/;

  const state = {
    status: {},
    peers: [],
    transfers: [],
    connection: 'connecting',
    loaded: false,
    sending: false,
    filter: 'all',
    query: '',
    peerQuery: ''
  };

  /* ---------- tiny DOM helpers ---------- */
  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];

  function el(tag, props = {}, children = []) {
    const node = document.createElement(tag);
    for (const [key, value] of Object.entries(props)) {
      if (value === undefined || value === null || value === false) continue;
      if (key === 'class') node.className = value;
      else if (key === 'text') node.textContent = value;
      else if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
      else node.setAttribute(key, value === true ? '' : String(value));
    }
    node.append(...[].concat(children).filter(child => child !== null && child !== undefined));
    return node;
  }

  function icon(name, cls = 'ic') {
    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('class', cls);
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(SVG_NS, 'use');
    use.setAttribute('href', `#i-${name}`);
    svg.append(use);
    return svg;
  }

  function text(node, value) {
    if (node) node.textContent = value ?? '—';
  }

  function emptyState(iconName, title, body, action = null) {
    return el('div', {class: 'empty-state'}, [
      icon(iconName, 'ic empty-icon'),
      el('h3', {text: title}),
      el('p', {class: 'muted', text: body}),
      action
    ]);
  }

  /* ---------- formatting ---------- */
  function size(bytes) {
    if (bytes === null || bytes === undefined || Number.isNaN(Number(bytes))) return '—';
    const n = Number(bytes);
    if (n < 1024) return `${n} B`;
    const units = ['KB', 'MB', 'GB', 'TB'];
    let value = n;
    let i = -1;
    do {
      value /= 1024;
      i++;
    } while (value >= 1024 && i < units.length - 1);
    return `${value.toFixed(value < 10 ? 1 : 0)} ${units[i]}`;
  }

  function relative(ts) {
    if (!ts) return '—';
    const seconds = Math.round((Date.now() - Number(ts)) / 1000);
    if (seconds < 5) return 'just now';
    if (seconds < 60) return `${seconds}s ago`;
    const minutes = Math.round(seconds / 60);
    if (minutes < 60) return `${minutes}m ago`;
    const hours = Math.round(minutes / 60);
    if (hours < 24) return `${hours}h ago`;
    return new Date(Number(ts)).toLocaleDateString(undefined, {month: 'short', day: 'numeric'});
  }

  const absolute = ts => (ts ? new Date(Number(ts)).toLocaleString() : '—');
  const isActive = t => ACTIVE.includes(t.status);
  const isOutgoing = t => /SEND|OUT|UPLOAD/i.test(String(t.direction || ''));
  const directionLabel = d => {
    const words = String(d || '').replace(/_/g, ' ').toLowerCase();
    return words ? words.charAt(0).toUpperCase() + words.slice(1) : '—';
  };
  const initials = name => {
    const parts = String(name || '?').split(/[\s\-_.]+/).filter(Boolean);
    return parts.slice(0, 2).map(p => p[0].toUpperCase()).join('') || '?';
  };
  const progressOf = t => {
    if (t.status === 'COMPLETED') return 100;
    if (!t.fileSize) return 0;
    return Math.max(0, Math.min(100, Math.floor(((t.transferredBytes || 0) * 100) / t.fileSize)));
  };

  /* ---------- feedback: toasts, clipboard, confirm ---------- */
  function toast(message, {error = false} = {}) {
    const region = $('#toast-region');
    const node = el('div', {class: `toast${error ? ' error' : ''}`}, [
      icon(error ? 'alert' : 'check'),
      el('span', {text: message})
    ]);
    const close = el('button', {class: 'toast-close', type: 'button', 'aria-label': 'Dismiss notification'}, [icon('x')]);
    node.append(close);

    let timer;
    const dismiss = () => {
      clearTimeout(timer);
      node.classList.add('leaving');
      setTimeout(() => node.remove(), 220);
    };
    close.addEventListener('click', dismiss);
    region.append(node);
    while (region.children.length > 4) region.firstElementChild.remove();
    timer = setTimeout(dismiss, error ? 6500 : 3800);
  }

  async function copy(value, message = 'Copied to clipboard') {
    // navigator.clipboard needs a secure context, which plain-HTTP LAN addresses are not.
    try {
      if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(value);
      } else {
        const area = el('textarea', {'aria-hidden': 'true'});
        area.value = value;
        area.style.cssText = 'position:fixed;opacity:0;pointer-events:none;top:0;left:0';
        document.body.append(area);
        area.select();
        const ok = document.execCommand('copy');
        area.remove();
        if (!ok) throw new Error('copy failed');
      }
      toast(message);
    } catch {
      toast('Copy is not available in this browser', {error: true});
    }
  }

  function confirmAction({title, message, confirmLabel = 'Confirm', keepLabel = 'Keep', danger = false}) {
    const dialog = $('#confirm-dialog');
    text($('#confirm-title'), title);
    text($('#confirm-message'), message);
    text($('#confirm-keep'), keepLabel);
    const ok = $('#confirm-ok');
    text(ok, confirmLabel);
    ok.className = danger ? 'btn btn-danger' : 'btn btn-primary';
    dialog.returnValue = '';
    dialog.showModal();
    return new Promise(resolve => {
      dialog.addEventListener('close', () => resolve(dialog.returnValue === 'ok'), {once: true});
    });
  }

  /* ---------- routing ---------- */
  function currentView() {
    const id = location.hash.slice(1);
    return VIEWS[id] ? id : 'overview';
  }

  function show(view) {
    $$('.view').forEach(section => {
      section.classList.toggle('active', section.id === `view-${view}`);
    });
    $$('.nav-link').forEach(link => {
      const on = link.dataset.view === view;
      link.classList.toggle('active', on);
      if (on) link.setAttribute('aria-current', 'page');
      else link.removeAttribute('aria-current');
    });
    text($('#page-title'), VIEWS[view]);
    document.title = `${VIEWS[view]} · LAN Transfer`;
  }

  function go(view) {
    if (currentView() === view && location.hash.slice(1) === view) {
      show(view);
      return;
    }
    location.hash = view; // hashchange handles the switch and keeps reloads on the same view
  }

  window.addEventListener('hashchange', () => {
    show(currentView());
    window.scrollTo({top: 0});
  });

  /* ---------- connection status ---------- */
  const CONNECTION_COPY = {
    connected: {label: 'Live updates', sub: 'Connected to the local hub', pill: 'Live'},
    connecting: {label: 'Connecting…', sub: 'Opening live connection', pill: 'Connecting'},
    reconnecting: {label: 'Reconnecting…', sub: 'Retrying automatically', pill: 'Reconnecting'}
  };

  function setConnection(name) {
    state.connection = CONNECTION_COPY[name] ? name : 'connecting';
    const copyFor = CONNECTION_COPY[state.connection];
    $('#connection').dataset.state = state.connection;
    text($('#ws-status'), copyFor.label);
    text($('#ws-sub'), copyFor.sub);
    const pill = $('#hero-status');
    pill.dataset.state = state.connection;
    text(pill, copyFor.pill);
  }

  /* ---------- rendering ---------- */
  function renderAll() {
    state.transfers.sort((a, b) => (Number(b.startedAt) || 0) - (Number(a.startedAt) || 0));
    renderHero();
    renderStats();
    renderPeers();
    renderRecent();
    renderLive();
    renderTable();
    renderSettings();
    updateSendState();
  }

  function renderHero() {
    const s = state.status;
    text($('#device-name'), s.hostname);
    text($('#device-address'), s.ipAddress ? `${s.ipAddress} · TCP ${s.tcpPort}` : 'Waiting for device details');
    $('#copy-address').disabled = !s.ipAddress;
  }

  function renderStats() {
    const t = state.transfers;
    text($('#tcp-port'), state.status.tcpPort);
    text($('#peer-count'), state.peers.length);
    text($('#active-count'), t.filter(isActive).length);
    text($('#completed-count'), t.filter(x => x.status === 'COMPLETED').length);
    text($('#failed-count'), t.filter(x => x.status === 'FAILED').length);
    text($('#count-all'), t.length);
    text($('#count-active'), t.filter(isActive).length);
    text($('#count-completed'), t.filter(x => x.status === 'COMPLETED').length);
    text($('#count-failed'), t.filter(x => x.status === 'FAILED').length);
  }

  function progressBar(t, pct) {
    const fill = el('span');
    fill.style.width = `${pct}%`;
    const cls = t.status === 'FAILED' ? 'failed' : t.status === 'COMPLETED' ? 'completed' : '';
    return el('div', {
      class: `progress ${cls}`.trim(),
      role: 'progressbar',
      'aria-label': `${t.filename || 'Transfer'} progress`,
      'aria-valuemin': '0',
      'aria-valuemax': '100',
      'aria-valuenow': pct
    }, [fill]);
  }

  function transferItem(t) {
    const outgoing = isOutgoing(t);
    const children = [
      el('div', {class: 'transfer-title'}, [
        el('strong', {class: 'truncate', title: t.filename, text: t.filename || 'Untitled'}),
        el('span', {class: `badge ${t.status}`, text: LABELS[t.status] || t.status})
      ]),
      el('div', {class: 'transfer-sub', text: `${directionLabel(t.direction)} · ${size(t.transferredBytes)} of ${size(t.fileSize)}`})
    ];
    if (isActive(t)) children.push(progressBar(t, progressOf(t)));
    return el('div', {class: 'transfer-item'}, [
      el('span', {class: 'file-icon'}, [icon(outgoing ? 'upload' : 'download')]),
      el('div', {class: 'transfer-main'}, children)
    ]);
  }

  function renderRecent() {
    const list = $('#recent-transfers');
    list.replaceChildren();
    const items = state.transfers.slice(0, 5);
    if (!items.length) {
      list.append(emptyState('history', 'No transfer activity yet', 'Send a file to a device and it will show up here.',
        el('button', {class: 'btn btn-primary', type: 'button', text: 'Send a file', onclick: () => go('send')})));
      return;
    }
    items.forEach(t => list.append(transferItem(t)));
  }

  function renderLive() {
    const list = $('#send-feedback');
    const active = state.transfers.filter(isActive);
    list.replaceChildren();
    text($('#live-summary'), active.length ? `${active.length} in flight` : 'Nothing in flight');
    $('#live-dot').classList.toggle('on', active.length > 0);
    if (!active.length) {
      list.append(emptyState('send', 'Nothing in flight', 'Queued and sending transfers appear here with live progress.'));
      return;
    }
    active.forEach(t => list.append(transferItem(t)));
  }

  function renderPeers() {
    const list = $('#peer-list');
    const select = $('#peer-select');
    const query = state.peerQuery.trim().toLowerCase();

    const visible = state.peers.filter(p => !query || [p.hostname, p.ipAddress, p.tcpPort, p.instanceId]
      .some(v => String(v ?? '').toLowerCase().includes(query)));

    // Keep the chosen destination when the list refreshes.
    const chosen = select.value;
    select.replaceChildren(new Option('Select a device', ''));
    state.peers.forEach(p => select.append(new Option(`${p.hostname || 'Unnamed device'} · ${p.ipAddress}`, p.instanceId)));
    select.value = state.peers.some(p => p.instanceId === chosen) ? chosen : '';

    list.replaceChildren();
    if (!state.peers.length) {
      list.append(emptyState('devices', 'No devices found',
        'Devices appear automatically when they announce themselves on your network. You can also register one by IP.',
        el('button', {class: 'btn btn-primary', type: 'button', text: 'Add device', onclick: openManual})));
    } else if (!visible.length) {
      list.append(emptyState('search', 'No matching devices', `Nothing matches “${state.peerQuery.trim()}”.`));
    }
    visible.forEach(p => list.append(peerCard(p)));

    text($('#peer-summary'), `${state.peers.length} discovered${query ? ` · ${visible.length} shown` : ''}`);
    updateSendState();
  }

  function peerCard(p) {
    const sendButton = el('button', {class: 'btn btn-secondary btn-block', type: 'button'}, [
      icon('send'),
      el('span', {text: 'Send file'})
    ]);
    sendButton.addEventListener('click', () => {
      $('#peer-select').value = p.instanceId;
      updateSendState();
      go('send');
    });

    const copyButton = el('button', {class: 'icon-btn small', type: 'button', title: 'Copy device ID', 'aria-label': 'Copy device ID'}, [icon('copy')]);
    copyButton.addEventListener('click', () => copy(p.instanceId, 'Device ID copied'));

    return el('article', {class: 'card peer-card'}, [
      el('div', {class: 'peer-top'}, [
        el('div', {class: 'peer-avatar', 'aria-hidden': 'true', text: initials(p.hostname)}),
        el('div', {class: 'peer-title'}, [
          el('strong', {title: p.hostname, text: p.hostname || 'Unnamed device'}),
          el('span', {class: 'peer-endpoint', text: `${p.ipAddress}:${p.tcpPort}`})
        ]),
        el('span', {class: 'status-pill online', text: 'Online'})
      ]),
      el('div', {class: 'peer-meta'}, [
        'Seen ',
        el('time', {'data-time': p.lastSeenTimestamp, text: relative(p.lastSeenTimestamp)})
      ]),
      el('div', {class: 'peer-id-row'}, [
        el('code', {class: 'peer-id', title: p.instanceId, text: p.instanceId}),
        copyButton
      ]),
      sendButton
    ]);
  }

  function filteredTransfers() {
    const query = state.query.trim().toLowerCase();
    return state.transfers.filter(t => {
      if (state.filter === 'active' && !isActive(t)) return false;
      if (state.filter === 'completed' && t.status !== 'COMPLETED') return false;
      if (state.filter === 'failed' && t.status !== 'FAILED') return false;
      return !query || String(t.filename ?? '').toLowerCase().includes(query);
    });
  }

  function transferRow(t) {
    const pct = progressOf(t);
    const cancel = isActive(t) ? el('button', {class: 'btn btn-ghost btn-sm', type: 'button', text: 'Cancel'}) : null;
    if (cancel) cancel.addEventListener('click', () => cancelTransfer(t, cancel));

    return el('tr', {}, [
      el('td', {class: 'file-cell'}, [el('span', {class: 'file-name', title: t.filename, text: t.filename || 'Untitled'})]),
      el('td', {text: directionLabel(t.direction)}),
      el('td', {}, [el('div', {class: 'progress-cell'}, [progressBar(t, pct), el('span', {class: 'pct', text: `${pct}%`})])]),
      el('td', {}, [
        el('span', {class: `badge ${t.status}`, text: LABELS[t.status] || t.status}),
        t.status === 'FAILED' && t.errorMessage ? el('div', {class: 'error-text', title: t.errorMessage, text: t.errorMessage}) : null
      ]),
      el('td', {class: 'time', 'data-time': t.startedAt, title: absolute(t.startedAt), text: relative(t.startedAt)}),
      el('td', {class: 'action-cell'}, [cancel])
    ]);
  }

  function renderTable() {
    const rows = filteredTransfers();
    $('#transfer-table').replaceChildren(...rows.map(transferRow));

    const empty = $('#transfer-empty');
    empty.hidden = rows.length > 0;
    if (!rows.length) {
      const none = state.transfers.length === 0;
      text($('#transfer-empty-title'), none ? 'No transfers yet' : 'No matching transfers');
      text($('#transfer-empty-text'), none
        ? 'Files you send or receive will show up here.'
        : 'Try a different search or status filter.');
    }
    renderStats();
  }

  function renderSettings() {
    const s = state.status;
    text($('#setting-tcp'), s.tcpPort);
    text($('#setting-udp'), s.udpPort);
    text($('#setting-concurrency'), s.maxConcurrentTransfers);
    text($('#setting-version'), s.version);
    renderThemePicker();
  }

  function renderThemePicker() {
    const mode = window.LanTheme ? LanTheme.get() : 'system';
    $$('#theme-picker [data-theme-option]').forEach(btn => {
      btn.setAttribute('aria-pressed', String(btn.dataset.themeOption === mode));
    });
  }

  /* ---------- send form ---------- */
  function updateFileUI() {
    const file = $('#file-input').files[0];
    $('#dropzone').classList.toggle('has-file', Boolean(file));
    text($('#file-label'), file ? file.name : 'Drop a file here or browse');
    text($('#file-meta'), file ? `${size(file.size)} · ${file.type || 'Unknown type'}` : 'Any file type, sent directly to the device');
    updateSendState();
  }

  function updateSendState() {
    const select = $('#peer-select');
    const peer = state.peers.find(p => p.instanceId === select.value);
    const hasFile = Boolean($('#file-input').files?.length);
    select.disabled = state.sending;
    $('#send-button').disabled = !(peer && hasFile) || state.sending;

    const hint = $('#peer-hint');
    if (!state.peers.length) {
      hint.replaceChildren('No devices online. ', el('a', {href: '#devices', text: 'Add one manually'}), '.');
    } else if (!peer) {
      hint.textContent = 'Choose the device that should receive the file.';
    } else {
      hint.textContent = `Sending to ${peer.hostname || 'device'} at ${peer.ipAddress}:${peer.tcpPort}`;
    }
  }

  function setSending(on) {
    state.sending = on;
    $('#upload-form').setAttribute('aria-busy', String(on));
    $('#upload-progress').hidden = !on;
    $('#send-button').querySelector('span').textContent = on ? 'Sending…' : 'Send file';
    if (on) setUploadProgress(0);
    updateSendState();
  }

  function setUploadProgress(ratio) {
    const pct = Math.round(ratio * 100);
    $('#upload-bar').style.width = `${pct}%`;
    text($('#upload-text'), ratio >= 1 ? 'Finishing up…' : `Uploading ${pct}%`);
  }

  function clearFile() {
    $('#file-input').value = '';
    updateFileUI();
  }

  function setupDropzone() {
    const zone = $('#dropzone');
    const input = $('#file-input');

    ['dragenter', 'dragover'].forEach(type => zone.addEventListener(type, event => {
      event.preventDefault();
      zone.classList.add('dragging');
    }));
    zone.addEventListener('dragleave', event => {
      if (!zone.contains(event.relatedTarget)) zone.classList.remove('dragging');
    });
    zone.addEventListener('drop', event => {
      event.preventDefault();
      zone.classList.remove('dragging');
      const files = event.dataTransfer?.files;
      if (!files?.length) return;
      if (files.length > 1) toast('Only one file can be sent at a time. Using the first.');
      const transfer = new DataTransfer();
      transfer.items.add(files[0]);
      input.files = transfer.files;
      input.dispatchEvent(new Event('change'));
    });

    // Stop the browser from opening a file dropped outside the zone.
    window.addEventListener('dragover', event => event.preventDefault());
    window.addEventListener('drop', event => {
      if (!zone.contains(event.target)) event.preventDefault();
    });
  }

  async function submitUpload(event) {
    event.preventDefault();
    if (state.sending) return;
    const file = $('#file-input').files[0];
    const peerId = $('#peer-select').value;
    const peer = state.peers.find(p => p.instanceId === peerId);
    if (!peer) {
      toast('Choose a destination device first', {error: true});
      $('#peer-select').focus();
      return;
    }
    if (!file) {
      toast('Choose a file to send', {error: true});
      $('#file-input').focus();
      return;
    }

    const data = new FormData();
    data.append('peerInstanceId', peerId);
    data.append('file', file);

    setSending(true);
    try {
      await LanApi.upload(data, setUploadProgress);
      toast(`Queued “${file.name}” for ${peer.hostname || 'device'}`);
      clearFile();
      await refresh({quiet: true});
    } catch (err) {
      toast(err.message, {error: true});
    } finally {
      setSending(false);
    }
  }

  /* ---------- manual device dialog ---------- */
  function openManual() {
    const form = $('#manual-peer-form');
    form.reset();
    setFieldError($('#manual-ip'), '');
    setFieldError($('#manual-port'), '');
    $('#manual-peer-dialog').showModal();
    $('#manual-ip').focus();
  }

  function setFieldError(input, message) {
    const errorNode = $(`#${input.id}-error`);
    input.setAttribute('aria-invalid', String(Boolean(message)));
    errorNode.hidden = !message;
    errorNode.textContent = message;
  }

  async function submitManualPeer(event) {
    event.preventDefault();
    const ipInput = $('#manual-ip');
    const portInput = $('#manual-port');
    const ip = ipInput.value.trim();
    const port = Number(portInput.value);

    const ipError = IPV4.test(ip) ? '' : 'Enter a valid IPv4 address, such as 192.168.1.105.';
    const portError = Number.isInteger(port) && port >= 1 && port <= 65535 ? '' : 'Enter a port between 1 and 65535.';
    setFieldError(ipInput, ipError);
    setFieldError(portInput, portError);
    if (ipError || portError) {
      (ipError ? ipInput : portInput).focus();
      return;
    }

    const submit = $('#manual-submit');
    submit.disabled = true;
    submit.textContent = 'Registering…';
    try {
      await LanApi.registerPeer({ipAddress: ip, tcpPort: port});
      $('#manual-peer-dialog').close();
      toast('Device endpoint registered');
      await refresh({quiet: true});
    } catch (err) {
      toast(err.message, {error: true});
    } finally {
      submit.disabled = false;
      submit.textContent = 'Register';
    }
  }

  /* ---------- transfer actions ---------- */
  async function cancelTransfer(t, button) {
    const ok = await confirmAction({
      title: 'Cancel transfer?',
      message: `Stop sending “${t.filename}”. This cannot be undone.`,
      confirmLabel: 'Cancel transfer',
      keepLabel: 'Keep going',
      danger: true
    });
    if (!ok) return;
    button.disabled = true;
    try {
      await LanApi.cancel(t.transferId);
      toast('Transfer cancelled');
    } catch (err) {
      button.disabled = false;
      toast(err.message, {error: true});
    }
  }

  /* ---------- data loading & live events ---------- */
  async function refresh({quiet = false} = {}) {
    const button = $('#refresh-button');
    button.classList.add('spinning');
    button.disabled = true;
    try {
      const [status, peers, transfers] = await Promise.all([LanApi.status(), LanApi.peers(), LanApi.transfers()]);
      state.status = status || {};
      state.peers = Array.isArray(peers) ? peers : [];
      state.transfers = Array.isArray(transfers) ? transfers : [];
      state.loaded = true;
      renderAll();
      if (!quiet) toast('Dashboard updated');
    } catch (err) {
      toast(err.message, {error: true});
    } finally {
      button.classList.remove('spinning');
      button.disabled = false;
    }
  }

  function peerEvent(event) {
    if (!event?.peer) return;
    const peer = event.peer;
    const index = state.peers.findIndex(p => p.instanceId === peer.instanceId);
    const gone = event.eventType === 'PEER_EXPIRED' || event.eventType === 'PEER_REMOVED';

    if (gone) {
      if (index >= 0) {
        const [removed] = state.peers.splice(index, 1);
        if (state.loaded) toast(`${removed.hostname || 'A device'} went offline`);
      }
    } else if (index >= 0) {
      state.peers[index] = peer;
    } else {
      state.peers.push(peer);
      if (state.loaded) toast(`New device found: ${peer.hostname || peer.ipAddress}`);
    }
    renderAll();
  }

  function announce(t) {
    const name = t.filename || 'file';
    if (t.status === 'COMPLETED') toast(`${isOutgoing(t) ? 'Sent' : 'Received'} “${name}”`);
    else if (t.status === 'FAILED') toast(`Transfer failed: ${name}${t.errorMessage ? ` (${t.errorMessage})` : ''}`, {error: true});
    else if (t.status === 'CANCELLED') toast(`Cancelled “${name}”`);
  }

  function transferEvent(event) {
    if (!event?.transferId) return;
    const index = state.transfers.findIndex(t => t.transferId === event.transferId);
    const prev = index >= 0 ? state.transfers[index] : null;

    // Merge only the fields the event actually carries, so partial updates never erase data.
    const next = {...prev, transferId: event.transferId};
    ['filename', 'direction', 'status', 'errorMessage'].forEach(key => {
      if (event[key] !== undefined) next[key] = event[key];
    });
    if (event.totalBytes !== undefined) next.fileSize = event.totalBytes;
    if (event.transferredBytes !== undefined) next.transferredBytes = event.transferredBytes;
    next.startedAt = prev?.startedAt || event.startedAt || Date.now();

    if (index >= 0) state.transfers[index] = next;
    else state.transfers.unshift(next);

    if (state.loaded && (!prev || prev.status !== next.status)) announce(next);
    renderAll();
  }

  /* ---------- keyboard ---------- */
  function onKeydown(event) {
    if (event.key !== '/' || event.metaKey || event.ctrlKey || event.altKey) return;
    const active = document.activeElement;
    if (active && /^(INPUT|TEXTAREA|SELECT)$/.test(active.tagName)) return;
    const target = currentView() === 'devices' ? $('#peer-search')
      : currentView() === 'history' ? $('#transfer-search')
      : null;
    if (target) {
      event.preventDefault();
      target.focus();
    }
  }

  /* ---------- wire up ---------- */
  function bind() {
    $('#refresh-button').addEventListener('click', () => refresh());
    $('#copy-address').addEventListener('click', () => {
      const s = state.status;
      if (s.ipAddress) copy(`${s.ipAddress}:${s.tcpPort}`, 'Address copied');
    });

    $('#manual-peer-button').addEventListener('click', openManual);
    $('#manual-peer-form').addEventListener('submit', submitManualPeer);
    $$('#manual-peer-dialog [data-close]').forEach(btn => btn.addEventListener('click', () => $('#manual-peer-dialog').close()));

    $('#peer-search').addEventListener('input', event => {
      state.peerQuery = event.target.value;
      renderPeers();
    });
    $('#peer-select').addEventListener('change', updateSendState);

    $('#file-input').addEventListener('change', updateFileUI);
    $('#clear-file').addEventListener('click', clearFile);
    $('#upload-form').addEventListener('submit', submitUpload);
    setupDropzone();

    $('#transfer-search').addEventListener('input', event => {
      state.query = event.target.value;
      renderTable();
    });
    $$('#status-filter [data-filter]').forEach(btn => btn.addEventListener('click', () => {
      state.filter = btn.dataset.filter;
      $$('#status-filter [data-filter]').forEach(other => other.setAttribute('aria-pressed', String(other === btn)));
      renderTable();
    }));

    $$('#theme-picker [data-theme-option]').forEach(btn => btn.addEventListener('click', () => {
      LanTheme.set(btn.dataset.themeOption);
      renderThemePicker();
    }));

    document.addEventListener('keydown', onKeydown);
    window.addEventListener('lan-status', event => setConnection(event.detail?.state));
    window.addEventListener('lan-connected', () => refresh({quiet: true}));
  }

  function init() {
    bind();
    setConnection('connecting');
    show(currentView());

    LanSocket.subscribe('/topic/peers', peerEvent);
    LanSocket.subscribe('/topic/transfers', transferEvent);
    LanSocket.start();
    refresh({quiet: true});

    // Keep relative timestamps fresh without re-rendering lists.
    setInterval(() => {
      $$('[data-time]').forEach(node => { node.textContent = relative(node.dataset.time); });
    }, 15000);
  }

  init();
})();
