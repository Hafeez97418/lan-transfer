window.LanApi = (() => {
  'use strict';

  const NETWORK_ERROR = 'Cannot reach the local service. Check that it is still running.';

  async function errorMessage(response) {
    const body = await response.json().catch(() => null);
    return body?.error || body?.message || `Request failed (${response.status})`;
  }

  async function request(url, {method = 'GET', body, headers = {}} = {}) {
    const init = {method, headers: {Accept: 'application/json', ...headers}, cache: 'no-store'};
    if (body !== undefined) {
      if (body instanceof FormData) {
        init.body = body; // let the browser set the multipart boundary
      } else {
        init.headers['Content-Type'] = 'application/json';
        init.body = JSON.stringify(body);
      }
    }

    let response;
    try {
      response = await fetch(url, init);
    } catch {
      throw new Error(NETWORK_ERROR);
    }
    if (!response.ok) throw new Error(await errorMessage(response));
    if (response.status === 204) return null;
    return response.json().catch(() => null);
  }

  /* fetch() cannot report upload progress, so uploads use XMLHttpRequest. */
  function upload(formData, onProgress) {
    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open('POST', '/api/transfers/send-upload');
      xhr.setRequestHeader('Accept', 'application/json');
      xhr.upload.onprogress = event => {
        if (event.lengthComputable && onProgress) onProgress(event.loaded / event.total);
      };
      xhr.onload = () => {
        let body = null;
        try { body = JSON.parse(xhr.responseText); } catch { /* non-JSON body */ }
        if (xhr.status >= 200 && xhr.status < 300) resolve(body);
        else reject(new Error(body?.error || body?.message || `Upload failed (${xhr.status})`));
      };
      xhr.onerror = () => reject(new Error('Upload interrupted. Check the connection and try again.'));
      xhr.onabort = () => reject(new Error('Upload cancelled.'));
      xhr.send(formData);
    });
  }

  return {
    status: () => request('/api/dashboard/status'),
    peers: () => request('/api/peers'),
    transfers: () => request('/api/transfers'),
    registerPeer: data => request('/api/peers/connect', {method: 'POST', body: data}),
    upload,
    cancel: id => request(`/api/transfers/${encodeURIComponent(id)}/cancel`, {method: 'POST'})
  };
})();
