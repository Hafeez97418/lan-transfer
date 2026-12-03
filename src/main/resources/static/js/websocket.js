/* STOMP 1.2 over WebSocket.
   Emits:  window 'lan-status'    detail.state = 'connecting' | 'connected' | 'reconnecting'
           window 'lan-connected' once per successful (re)connect, so callers can resync state. */
window.LanSocket = (() => {
  'use strict';

  const CLIENT_BEAT_MS = 10000;          // we promise to send a heart-beat this often
  const MAX_BACKOFF_MS = 10000;
  const topics = new Map();              // destination -> handler
  let socket = null;
  let connected = false;
  let stopped = true;
  let backoff = 500;
  let retryTimer = null;
  let beatTimer = null;
  let watchdogTimer = null;
  let lastReceived = 0;

  const emit = (state, detail = {}) =>
    window.dispatchEvent(new CustomEvent('lan-status', {detail: {state, ...detail}}));

  function frame(command, headers = {}, body = '') {
    const lines = Object.entries(headers).map(([k, v]) => `${k}:${v}`).join('\n');
    return `${command}\n${lines}\n\n${body}\0`;
  }

  function send(data) {
    if (socket && socket.readyState === WebSocket.OPEN) socket.send(data);
  }

  function subscribeFrame(topic) {
    return frame('SUBSCRIBE', {id: topic, destination: topic, ack: 'auto'});
  }

  function stopTimers() {
    clearInterval(beatTimer);
    clearInterval(watchdogTimer);
    beatTimer = watchdogTimer = null;
  }

  function scheduleReconnect() {
    clearTimeout(retryTimer);
    const delay = backoff;
    backoff = Math.min(backoff * 2, MAX_BACKOFF_MS);
    emit('reconnecting', {delayMs: delay});
    retryTimer = setTimeout(connect, delay);
  }

  function connect() {
    if (stopped) return;
    clearTimeout(retryTimer);
    if (socket && (socket.readyState === WebSocket.CONNECTING || socket.readyState === WebSocket.OPEN)) return;

    const protocol = location.protocol === 'https:' ? 'wss' : 'ws';
    socket = new WebSocket(`${protocol}://${location.host}/ws`);
    socket.onopen = () => {
      lastReceived = Date.now();
      send(frame('CONNECT', {'accept-version': '1.2', 'heart-beat': `${CLIENT_BEAT_MS},${CLIENT_BEAT_MS}`}));
    };
    socket.onmessage = event => {
      lastReceived = Date.now();
      receive(event.data);
    };
    socket.onclose = () => {
      connected = false;
      stopTimers();
      if (!stopped) scheduleReconnect();
    };
    socket.onerror = () => socket.close();
  }

  function onConnected(headers) {
    connected = true;
    backoff = 500;
    const [serverCanSend = 0, serverWants = 0] = (headers['heart-beat'] || '0,0').split(',').map(Number);

    // Send a heart-beat no more often than the server asks for (STOMP 1.2 section 9.5).
    stopTimers();
    beatTimer = setInterval(() => send('\n'), Math.max(CLIENT_BEAT_MS, serverWants));

    // If the server promises beats and none arrive for a while, the connection is dead.
    if (serverCanSend > 0) {
      watchdogTimer = setInterval(() => {
        if (Date.now() - lastReceived > serverCanSend * 3 && socket) socket.close();
      }, 1000);
    }

    topics.forEach((_, topic) => send(subscribeFrame(topic)));
    emit('connected');
    window.dispatchEvent(new Event('lan-connected'));
  }

  function receive(raw) {
    for (const packet of raw.split('\0')) {
      const text = packet.replace(/^\n+/, ''); // strip heart-beat newlines between frames
      if (!text) continue;

      const split = text.indexOf('\n\n');
      const head = split < 0 ? text : text.slice(0, split);
      const body = split < 0 ? '' : text.slice(split + 2);
      const [command, ...lines] = head.split('\n');

      const headers = {};
      lines.forEach(line => {
        const i = line.indexOf(':');
        if (i > 0) headers[line.slice(0, i)] = line.slice(i + 1);
      });

      if (command === 'CONNECTED') {
        onConnected(headers);
      } else if (command === 'MESSAGE') {
        try {
          topics.get(headers.destination)?.(JSON.parse(body));
        } catch (err) {
          console.debug('Ignored malformed update', err);
        }
      } else if (command === 'ERROR') {
        console.warn('STOMP error from server:', headers.message, body);
      }
    }
  }

  function subscribe(topic, handler) {
    topics.set(topic, handler);
    if (connected) send(subscribeFrame(topic));
  }

  // Browsers drop sockets silently while sleeping or switching networks; reconnect right away when back online.
  window.addEventListener('online', () => {
    if (connected || stopped) return;
    backoff = 500;
    connect();
  });

  return {
    start() {
      if (!stopped) return;
      stopped = false;
      emit('connecting');
      connect();
    },
    subscribe,
    isConnected: () => connected
  };
})();
