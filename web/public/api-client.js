// Translate screen operation names into real API calls.
// Add the remaining operations here as their screens are connected.
(function (root) {
  'use strict';

  function createClient(api) {
    function session() {
      const role = api.getRole();
      if (role === 'ACCOUNT_HOLDER') {
        return { role: 'member' };
      }
      if (role === 'CONTENT_MANAGER') {
        return { role: 'manager' };
      }
      return null;
    }

    // P2 and R1 return pages, rather than a plain array. Read every page so
    // accounts with more than twenty profiles still show all their profiles.
    async function readAll(path) {
      const items = [];
      let page = 0;
      let totalPages;
      do {
        const result = await api.request(path + '?page=' + page + '&size=20');
        if (!result || !Array.isArray(result.content) ||
            !Number.isInteger(result.totalPages) || result.totalPages < 0 ||
            result.page !== page) {
          throw new Error('The API returned an invalid page for ' + path + '.');
        }
        items.push(...result.content);
        totalPages = result.totalPages;
        page++;
      } while (page < totalPages);
      return items;
    }

    function profileForScreen(profile, classifications) {
      const classification = classifications.find(function (item) {
        return String(item.id) === String(profile.ageClassificationId);
      });
      if (!classification) {
        throw new Error('The profile refers to an unknown age classification.');
      }
      // Keep the real ID separate from the display age. They are different values.
      return {
        id: String(profile.id),
        name: profile.name,
        ageClassificationId: profile.ageClassificationId,
        age: classification.minimumAge,
        image: safeImage(profile.imageUrl)
      };
    }

    function safeImage(value) {
      // API images are URLs, not uploaded files or executable URL schemes.
      if (typeof value !== 'string') {
        return '';
      }
      try {
        const image = new URL(value, root.location ? root.location.href : 'http://localhost/');
        if (image.protocol === 'https:' || image.protocol === 'http:') {
          return image.href;
        }
      } catch {
        return '';
      }
      return '';
    }

    async function request(operation, values = {}) {
      if (operation === 'login') {
        await api.login(values.email, values.password);
        const current = session();
        if (!current) {
          api.clearSession();
          throw new Error('The API returned an unsupported account role.');
        }
        return current;
      }
      if (operation === 'profiles') {
        const profiles = await readAll('/profiles');
        if (profiles.length === 0) {
          return [];
        }
        const classifications = await readAll('/age-classifications');
        return profiles.map(function (profile) {
          return profileForScreen(profile, classifications);
        });
      }
      if (operation === 'profile') {
        const profile = await api.request('/profiles/' + encodeURIComponent(values.id));
        const classifications = await readAll('/age-classifications');
        return profileForScreen(profile, classifications);
      }
      if (operation === 'linkInvitation') {
        return api.request('/invitations/' + encodeURIComponent(values.code) + '/acceptances', {
          method: 'POST'
        });
      }
      const error = new Error('This screen is not connected to the API yet. Login and profile selection are connected.');
      error.code = 'NOT_CONNECTED';
      throw error;
    }

    return { request: request, session: session, signOut: api.clearSession };
  }

  const library = { createClient: createClient };
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = library;
  } else {
    root.StreamFlixApiClient = library;
  }
})(globalThis);
