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

    // Age classifications are fixed. Reuse them across the list and forms.
    let classifications = null;
    async function getClassifications() {
      if (!classifications) {
        classifications = await readAll('/age-classifications');
        classifications.sort(function (a, b) {
          return a.minimumAge - b.minimumAge;
        });
      }
      return classifications;
    }

    // Form choices use database IDs as values and human-readable labels.
    async function profileOptions(includePreferences) {
      const ages = await getClassifications();
      const choices = { ages: ages };
      if (includePreferences) {
        const genres = await readAll('/genres');
        const guides = await readAll('/viewing-guidelines');
        choices.genres = genres.map(function (item) {
          return [item.id, item.name];
        });
        choices.guidelines = guides.map(function (item) {
          return [item.id, item.name];
        });
      }
      return choices;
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
        const ages = await getClassifications();
        return profiles.map(function (profile) {
          return profileForScreen(profile, ages);
        });
      }
      if (operation === 'profile') {
        const profile = await api.request('/profiles/' + encodeURIComponent(values.id));
        return profileForScreen(profile, await getClassifications());
      }
      if (operation === 'options') {
        return profileOptions(values.preferences);
      }
      if (operation === 'saveProfile') {
        let path = '/profiles';
        let method = 'POST';
        if (values.id) {
          path += '/' + encodeURIComponent(values.id);
          method = 'PUT';
        }
        const ages = await getClassifications();
        const profile = await api.request(path, {
          method: method,
          body: {
            name: values.name.trim(),
            ageClassificationId: Number(values.age),
            imageUrl: values.image.trim() || null
          }
        });
        return profileForScreen(profile, ages);
      }
      if (operation === 'deleteProfile') {
        return api.request('/profiles/' + encodeURIComponent(values.id), { method: 'DELETE' });
      }
      if (operation === 'preferences') {
        const pref = await api.request('/profiles/' + encodeURIComponent(values.profileId) + '/preferences');
        return {
          genres: pref.genreIds,
          type: pref.contentType === 'ALL' ? '' : pref.contentType.toLowerCase(),
          minAge: pref.minAgeClassificationId,
          maxAge: pref.maxAgeClassificationId,
          excluded: pref.excludedGuidelineIds
        };
      }
      if (operation === 'savePreferences') {
        return api.request('/profiles/' + encodeURIComponent(values.profileId) + '/preferences', {
          method: 'PUT',
          body: {
            genreIds: (values.genres || []).map(Number),
            contentType: values.type ? values.type.toUpperCase() : 'ALL',
            minAgeClassificationId: Number(values.minAge),
            maxAgeClassificationId: Number(values.maxAge),
            excludedGuidelineIds: (values.excluded || []).map(Number)
          }
        });
      }
      if (operation === 'linkInvitation') {
        return api.request('/invitations/' + encodeURIComponent(values.code) + '/acceptances', {
          method: 'POST'
        });
      }
      const error = new Error('This screen is not connected to the API yet. Login and profile management are connected.');
      error.code = 'NOT_CONNECTED';
      throw error;
    }

    return { request: request, session: session, signOut: api.logout };
  }

  const library = { createClient: createClient };
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = library;
  } else {
    root.StreamFlixApiClient = library;
  }
})(globalThis);
