const test = require('node:test');
const assert = require('node:assert/strict');
const { createClient } = require('../public/api-client.js');

test('profile forms use classification IDs and clear a removed image', async function () {
  const calls = [];
  const client = createClient({
    async request(path, options) {
      if (path === '/age-classifications?page=0&size=20') {
        return { page: 0, totalPages: 1, content: [{ id: 8, minimumAge: 12 }] };
      }
      calls.push({ path, options });
      if (options.method !== 'DELETE') {
        return { id: 23, ...options.body };
      }
    }
  });

  const profile = await client.request('saveProfile', { name: ' Ana ', age: '8', image: '' });
  assert.equal(profile.age, 12);
  assert.equal(calls[0].path, '/profiles');
  assert.equal(calls[0].options.method, 'POST');
  assert.deepEqual(calls[0].options.body, { name: 'Ana', ageClassificationId: 8, imageUrl: null });

  await client.request('saveProfile', { id: '23', name: 'Ana', age: '8', image: 'https://example.test/a.jpg' });
  assert.equal(calls[1].path, '/profiles/23');
  assert.equal(calls[1].options.method, 'PUT');
  assert.equal(calls[1].options.body.imageUrl, 'https://example.test/a.jpg');
  await client.request('deleteProfile', { id: '23' });
  assert.deepEqual(calls[2], { path: '/profiles/23', options: { method: 'DELETE' } });
});

test('preferences keep genres separate from exclusions and allow clearing both lists', async function () {
  const client = createClient({
    async request(path, options) {
      assert.equal(path, '/profiles/23/preferences');
      if (options) {
        assert.equal(options.method, 'PUT');
        return options.body;
      }
      return {
        genreIds: [9], contentType: 'SERIES', minAgeClassificationId: 2,
        maxAgeClassificationId: 8, excludedGuidelineIds: [3]
      };
    }
  });
  const form = await client.request('preferences', { profileId: '23' });
  assert.deepEqual(form, { genres: [9], type: 'series', minAge: 2, maxAge: 8, excluded: [3] });
  const cleared = await client.request('savePreferences', {
    profileId: '23', type: '', minAge: '1', maxAge: '8', genres: [], excluded: []
  });
  assert.deepEqual(cleared, {
    genreIds: [], contentType: 'ALL', minAgeClassificationId: 1,
    maxAgeClassificationId: 8, excludedGuidelineIds: []
  });
});
