window.LanApi = (() => {
  async function request(url, options = {}) {
    const response = await fetch(url, {headers: options.body instanceof FormData ? {} : {'Content-Type':'application/json', ...(options.headers || {})}, ...options});
    const body = response.status === 204 ? null : await response.json().catch(() => null);
    if (!response.ok) throw new Error(body?.error || `Request failed (${response.status})`);
    return body;
  }
  return {status: () => request('/api/dashboard/status'), peers: () => request('/api/peers'), transfers: () => request('/api/transfers'),
    registerPeer: data => request('/api/peers/connect',{method:'POST',body:JSON.stringify(data)}),
    upload: data => request('/api/transfers/send-upload',{method:'POST',body:data}),
    cancel: id => request(`/api/transfers/${encodeURIComponent(id)}/cancel`,{method:'POST'})};
})();
