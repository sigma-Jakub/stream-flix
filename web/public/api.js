// Shared HTTP helper for the real Spring Boot API.
// It is separate from demo-store.js: loading this file does not switch the app
// to the real backend or silently use sample data if a request fails.
(function (root) {
  'use strict';

  // Use Nginx on the same origin as the website, not a hard-coded API port.
  const API_BASE = '/api/v1';

  // For this example the token stays in memory and disappears after a reload.
  // Do not store passwords here. The real backend decides which role is allowed.
  let accessToken = '';
  let role = '';
  let expiresAt = 0;

  function makeError(message, status, details) {
    const error = new Error(message);
    error.status = status;
    error.details = details || [];
    return error;
  }

  function clearSession() {
    accessToken = '';
    role = '';
    expiresAt = 0;
  }

  function saveSession(tokenResponse) {
    if (!tokenResponse || !tokenResponse.accessToken) {
      throw makeError('The login response did not contain an access token.', 0);
    }
    accessToken = tokenResponse.accessToken;
    role = tokenResponse.role;
    expiresAt = Date.now() + Number(tokenResponse.expiresIn) * 1000;
  }

  // Examples:
  // request('/profiles?page=0&size=20')
  // request('/profiles', { method: 'POST', body: profileValues })
  // request('/profiles/12', { method: 'DELETE' })
  async function request(path, options = {}) {
    // Restrict calls to this API. Never attach a token to a caller's external URL.
    if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//') || path.includes('\\')) {
      throw makeError('Use an API path starting with one slash, such as /profiles.', 0);
    }

    let method = 'GET';
    if (options.method) {
      method = options.method.toUpperCase();
    }
    let authenticated = true;
    if (options.authenticated === false) {
      authenticated = false;
    }

    const headers = { Accept: 'application/json' };
    if (authenticated) {
      if (expiresAt && Date.now() >= expiresAt) {
        clearSession();
      }
      if (!accessToken) {
        throw makeError('Log in before using this action.', 401);
      }
      headers.Authorization = 'Bearer ' + accessToken;
    }

    const settings = { method: method, headers: headers, redirect: 'error' };
    if (options.body !== undefined) {
      // Only requests with a body need Content-Type. GET and DELETE can be empty.
      headers['Content-Type'] = 'application/json';
      settings.body = JSON.stringify(options.body);
    }

    let response;
    try {
      response = await root.fetch(API_BASE + path, settings);
    } catch (error) {
      // A timeout/network failure does not prove that a write was rejected.
      // Let the screen preserve the form rather than automatically retry a POST.
      throw makeError('The API could not be reached. Check the connection and the result before retrying a change.', 0);
    }

    // 401 means the token is no longer accepted. A 403 does NOT log the user out:
    // it may mean ownership/role denial or a payment block on viewing creation.
    if (response.status === 401 && authenticated) {
      clearSession();
    }

    // DELETE endpoints in the specification return 204 with no JSON body.
    if (response.ok && response.status === 204) {
      return null;
    }

    let text;
    try {
      text = await response.text();
    } catch (error) {
      throw makeError('The API response could not be read. Check the result before retrying a change.', response.status);
    }
    let data = null;
    if (text !== '') {
      try {
        data = JSON.parse(text);
      } catch (error) {
        if (response.ok) {
          throw makeError('The API returned something other than JSON. Check the API address and Nginx configuration.', response.status);
        }
        // Do not display a proxy's HTML error page as an application message.
      }
    }

    if (!response.ok) {
      let message = 'The request failed (HTTP ' + response.status + ').';
      if (data && typeof data.message === 'string') {
        message = data.message;
      }
      throw makeError(message, response.status, data && data.details);
    }

    return data;
  }

  async function login(email, password) {
    clearSession();
    // A3 is public: a user cannot have a token before logging in.
    const tokenResponse = await request('/auth/tokens', {
      method: 'POST',
      authenticated: false,
      body: { email: email, password: password }
    });
    saveSession(tokenResponse);
    return tokenResponse;
  }

  async function logout() {
    try {
      await request('/auth/tokens/current', { method: 'DELETE' });
    } finally {
      // Always sign out locally, even when the server cannot be reached.
      clearSession();
    }
  }

  function getRole() {
    if (expiresAt && Date.now() >= expiresAt) {
      clearSession();
    }
    return role;
  }

  const api = {
    request: request,
    login: login,
    logout: logout,
    getRole: getRole,
    clearSession: clearSession
  };

  // The browser uses StreamFlixApi; Node tests load the same helper with require.
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  } else {
    root.StreamFlixApi = api;
  }
})(globalThis);
