// Keep these variables inside this file so they do not clash with other scripts.
(function () {
  'use strict';

  // Real requests are the default. Sample data is available only when explicitly
  // opening index.html?mode=demo; an API failure never falls back to dummy data.
  const demoMode = new URLSearchParams(location.search).get('mode') === 'demo';
  const client = demoMode
    ? StreamFlixDemo.createClient()
    : StreamFlixApiClient.createClient(StreamFlixApi);
  const main = document.getElementById('main');
  const modal = document.getElementById('modal');
  const notification = document.getElementById('notification');
  let selectedProfile = null;
  let pendingInvitation = '';
  let invitationFeedback = '';
  let revision = 0;
  let player = null;
  let modalConfirm = null;
  try {
    pendingInvitation = sessionStorage.getItem('streamflix-demo-invitation') || '';
  } catch {
    /* Optional browser storage. */
  }
  // Escape typed text before putting it into HTML. This keeps characters such
  // as < and > as visible text instead of treating them as HTML tags.
  function escape(value) {
    if (value === null || value === undefined) {
      return '';
    }
    let text = String(value);
    text = text.replaceAll('&', '&amp;');
    text = text.replaceAll('<', '&lt;');
    text = text.replaceAll('>', '&gt;');
    text = text.replaceAll('"', '&quot;');
    text = text.replaceAll("'", '&#39;');
    return text;
  }

  // Build a local screen URL, for example #title?id=t1. URLSearchParams safely
  // handles spaces and other characters in the values.
  function url(name, values = {}) {
    const parameters = new URLSearchParams();
    const keys = Object.keys(values);
    for (let index = 0; index < keys.length; index++) {
      const key = keys[index];
      const value = values[key];
      if (value !== '' && value !== null && value !== undefined) {
        parameters.set(key, value);
      }
    }
    const query = parameters.toString();
    if (query === '') {
      return '#' + name;
    }
    return '#' + name + '?' + query;
  }
  function link(text, name, values = {}, style = 'button') {
    return `<a class="${style}" href="${escape(url(name, values))}">${escape(text)}</a>`;
  }
  function button(text, action, attrs = '', style = '') {
    return `<button type="button" class="${style}" data-action="${action}" ${attrs}>${escape(text)}</button>`;
  }
  function heading(title, subtitle = '') {
    return `<div class="page-heading">
<h1>${escape(title)}</h1>${subtitle ? `<p>${escape(subtitle)}</p>` : ''}</div>`;
  }
  function date(value) {
    return value
      ? new Intl.DateTimeFormat('en-GB', {
          dateStyle: 'medium'
        }).format(new Date(value))
      : 'Not active';
  }
  function money(value) {
    return new Intl.NumberFormat('en-GB', {
      style: 'currency',
      currency: 'EUR'
    }).format(value);
  }
  function duration(seconds) {
    return `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`;
  }
  function field(label, name, value = '', type = 'text', attrs = '') {
    return `<div class="field">
<label for="${name}">${escape(label)}</label>
<input id="${name}" name="${name}" type="${type}" value="${escape(value)}" ${attrs}>
</div>`;
  }
  // An option can be a plain value or a pair: [value sent, label displayed].
  function select(label, name, options, value = '', attrs = '') {
    let optionHtml = '';
    for (let index = 0; index < options.length; index++) {
      let optionValue = options[index];
      let optionLabel = options[index];
      if (Array.isArray(options[index])) {
        optionValue = options[index][0];
        optionLabel = options[index][1];
      }
      let selected = '';
      if (String(optionValue) === String(value)) {
        selected = ' selected';
      }
      optionHtml += `<option value="${escape(optionValue)}"${selected}>${escape(optionLabel)}</option>`;
    }
    return `<div class="field">
      <label for="${name}">${escape(label)}</label>
      <select id="${name}" name="${name}" ${attrs}>${optionHtml}</select>
    </div>`;
  }
  function checks(label, name, values, chosen = []) {
    return `<fieldset>
<legend>${escape(label)}</legend>
<div class="checks">${values
      .map(function (v) {
        const value = Array.isArray(v) ? v[0] : v;
        const label = Array.isArray(v) ? v[1] : v;
        return `<label>
<input type="checkbox" name="${name}" value="${escape(value)}"${chosen.includes(value) ? ' checked' : ''}>${escape(label)}</label>`;
      })
      .join('')}</div>
</fieldset>`;
  }
  function alertSlot() {
    return '<div class="form-error" role="alert" hidden></div>';
  }
  function form(kind, content, wide = false, attrs = '') {
    return `<form data-form="${kind}" class="form-card${wide ? ' form-wide' : ''}" ${attrs}>${content}${alertSlot()}</form>`;
  }
  function submit(text, extra = '') {
    return `<div class="button-row form-actions">
<button class="primary" type="submit">${escape(text)}</button>${extra}</div>`;
  }
  function empty(title, text, action = '') {
    return `<div class="empty-state">
<h2>${escape(title)}</h2>
<p>${escape(text)}</p>${action}</div>`;
  }
  function poster(title) {
    return `<a class="poster" href="${escape(
      url('title', {
        id: title.id
      })
    )}" aria-label="View ${escape(title.name)}">
<span>Poster placeholder</span>
</a>`;
  }
  function tags(values) {
    return `<div class="tags">${values
      .map(function (v) {
        return `<span class="tag">${escape(v)}</span>`;
      })
      .join('')}</div>`;
  }
  function table(headers, rows, caption = '') {
    return `<div class="table-wrap">
<table>${caption ? `<caption>${escape(caption)}</caption>` : ''}<thead>
<tr>${headers
      .map(function (h) {
        return `<th scope="col">${escape(h)}</th>`;
      })
      .join('')}</tr>
</thead>
<tbody>${rows.join('')}</tbody>
</table>
</div>`;
  }
  function row(cells) {
    return `<tr>${cells
      .map(function (c) {
        return `<td>${c}</td>`;
      })
      .join('')}</tr>`;
  }
  function card(t, saved = false) {
    return `<article class="card">${poster(t)}<h2>${escape(t.name)}</h2>
<p>${escape(t.type === 'series' ? 'Series' : 'Film')} · ${t.age === 0 ? 'All ages' : t.age + '+'} · ${escape(t.qualities.join('/'))}</p>${link(
      'View details',
      'title',
      {
        id: t.id
      }
    )}${saved ? button('Remove from list', 'watch-remove', `data-id="${escape(t.id)}"`) : ''}</article>`;
  }
  function getRoute() {
    const parts = location.hash.slice(1).split('?');
    const name = parts[0] || 'login';
    const search = new URLSearchParams(parts[1] || '');
    const parameters = {};
    search.forEach(function (value, key) {
      parameters[key] = value;
    });
    return {
      name: name,
      p: parameters,
      hash: location.hash || '#login'
    };
  }
  function go(name, p = {}) {
    const next = url(name, p);
    if (location.hash === next) {
      render();
    } else {
      location.hash = next;
    }
  }
  function toast(message, error = false) {
    notification.textContent = message;
    notification.className = 'notification' + (error ? ' error' : '');
    notification.hidden = false;
  }
  function rememberInvitation(code) {
    pendingInvitation = code;
    try {
      if (code) {
        sessionStorage.setItem('streamflix-demo-invitation', code);
      } else {
        sessionStorage.removeItem('streamflix-demo-invitation');
      }
    } catch {
      /* In-memory fallback. */
    }
  }
  // The navigation depends on whether someone is logged in and their role.
  // Hiding a link is for presentation; the real API must still check permission.
  function navigation(route) {
    const session = client.session();
    const nav = document.getElementById('navigation');
    let routes;
    let identity = '';
    let home = 'login';

    if (!session) {
      routes = [
        ['Log in', 'login'],
        ['Register', 'register']
      ];
    } else if (session.role === 'manager') {
      routes = [
        ['Titles', 'manager'],
        ['Seasons & episodes', 'manager-episodes'],
        ['Metadata', 'metadata']
      ];
      identity = 'Content manager';
      home = 'manager';
    } else {
      routes = [
        ['Catalogue', 'catalogue'],
        ['Watch list', 'watch-list'],
        ['Plans', 'subscriptions'],
        ['Payments', 'payments'],
        ['Invite', 'invitations'],
        ['Profiles', 'profiles']
      ];
      identity = 'Choose a profile';
      if (selectedProfile) {
        identity = selectedProfile.name;
      }
      home = 'profiles';
    }

    let html = '';
    for (let index = 0; index < routes.length; index++) {
      const label = routes[index][0];
      const name = routes[index][1];
      let current = '';
      if (route === name) {
        current = ' aria-current="page"';
      }
      html += `<a href="${url(name)}"${current}>${label}</a>`;
    }
    if (session) {
      html += button('Sign out', 'logout', '', 'link-button');
    }
    nav.innerHTML = html;
    document.getElementById('identity').textContent = identity;
    document.querySelector('.brand').href = url(home);
  }
  function setError(container, error) {
    const slot = container.querySelector('[role="alert"]');
    if (slot) {
      slot.textContent = error.message || 'This action could not be completed.';
      slot.hidden = false;
      slot.scrollIntoView({
        block: 'nearest'
      });
    } else {
      toast(error.message, true);
    }
  }
  function openModal(title, content, confirm = null, confirmText = 'Confirm') {
    modalConfirm = confirm;
    document.getElementById('modal-content').innerHTML =
      `<h2 id="modal-title">${escape(title)}</h2>${content}${alertSlot()}<div class="button-row">${button('Close', 'modal-close')}${confirm ? button(confirmText, 'modal-confirm', '', 'primary') : ''}</div>`;
    if (!modal.open) {
      modal.showModal();
    }
  }
  async function requireProfile() {
    if (!selectedProfile) {
      go('profiles');
      return null;
    }
    try {
      selectedProfile = await client.request('profile', {
        id: selectedProfile.id
      });
      return selectedProfile;
    } catch (e) {
      selectedProfile = null;
      go('profiles');
      toast(e.message, true);
      return null;
    }
  }

  // async/await waits for data before updating a screen. try/catch handles failures.
  // Each function below builds one screen. Template literals let us write HTML
  // across several lines and insert escaped values with ${...}.
  const views = {
    async login(p) {
      return (
        heading('Welcome back', 'Log in to continue to StreamFlix.') +
        form(
          'login',
          field('Email', 'email', '', 'email', 'required autocomplete="username"') +
            field(
              'Password',
              'password',
              '',
              'password',
              'required autocomplete="current-password"'
            ) +
            submit('Log in') +
            `<div class="form-links">${link('Forgot password? Reset it', 'forgot-password', {}, '')}${link('New here? Create an account', 'register', {}, '')}</div>`
        )
      );
    },
    async register(p) {
      if (p.invite) {
        rememberInvitation(p.invite);
      }
      return (
        heading('Create your account', 'An account for all your household profiles.') +
        form(
          'register',
          field('Email', 'email', '', 'email', 'required autocomplete="email"') +
            field(
              'Password',
              'password',
              '',
              'password',
              'required minlength="8" autocomplete="new-password"'
            ) +
            field(
              'Confirm password',
              'confirm',
              '',
              'password',
              'required autocomplete="new-password"'
            ) +
            (pendingInvitation
              ? field(
                  'Invitation code (from link)',
                  'invitation',
                  pendingInvitation,
                  'text',
                  'readonly'
                )
              : '') +
            submit('Create account') +
            `<div class="form-links">${link('Already registered? Log in', 'login', {}, '')}</div>`
        )
      );
    },
    async 'check-email'(p) {
      return (
        heading('Check your email', 'Verify your email address before logging in.') +
        `<div class="form-card">
          <div class="notice">
            <h2>Activate your account</h2>
            <p>Open the verification link for ${escape(p.email || 'your email address')}.</p>
          </div>
          <p>After verifying your email, return here to log in.</p>
          ${link('Back to log in', 'login', {}, 'button primary full')}
        </div>`
      );
    },
    async verify(p) {
      try {
        await client.request('verify', {
          token: p.token
        });
        return (
          heading('Email verified', 'Your account is ready to use.') +
          `<div class="form-card">
<div class="notice">Your email address has been verified.</div>${link('Continue to log in', 'login', {}, 'button primary full')}</div>`
        );
      } catch (e) {
        return (
          heading('Verification link unavailable') +
          empty(
            'We could not activate the account',
            e.message,
            link('Return to log in', 'login')
          )
        );
      }
    },
    async 'forgot-password'() {
      return (
        heading(
          'Forgot your password?',
          'Request an email link to reset your password.'
        ) +
        form(
          'recovery',
          field('Email', 'email', '', 'email', 'required autocomplete="email"') +
            submit('Send recovery link') +
            `<div class="form-links">${link('Back to log in', 'login', {}, '')}</div>`
        )
      );
    },
    async 'recovery-sent'() {
      return (
        heading('Check your email') +
        `<div class="form-card">
          <div class="notice">If this address belongs to an account, check its email for recovery instructions.</div>
          ${link('Back to log in', 'login', {}, 'button primary full')}
        </div>`
      );
    },
    async 'reset-password'(p) {
      return (
        heading(
          'Choose a new password',
          'Reset your password using the link from your email.'
        ) +
        form(
          'reset-password',
          `<input type="hidden" name="token" value="${escape(p.token || '')}">` +
            field(
              'New password',
              'password',
              '',
              'password',
              'required minlength="8" autocomplete="new-password"'
            ) +
            field(
              'Confirm new password',
              'confirm',
              '',
              'password',
              'required autocomplete="new-password"'
            ) +
            submit('Save password') +
            `<div class="form-links">${link('Request a new recovery link', 'forgot-password', {}, '')}</div>`
        )
      );
    },
    async profiles() {
      const profiles = await client.request('profiles');
      return (
        heading(
          "Who's watching?",
          'Choose a profile or manage your household profiles.'
        ) +
        (invitationFeedback
          ? `<div class="notice">${escape(invitationFeedback)} ${pendingInvitation ? button('Retry invitation linking', 'invite-retry', '', 'small') : ''}</div>`
          : '') +
        (profiles.length
          ? `<div class="profile-cards">${profiles
              .map(function (p) {
                return `<article class="card">${avatar(p)}<h2>${escape(p.name)}</h2>
<p>${p.age === 0 ? 'All ages' : p.age + '+'}</p>${button('Select profile', 'profile-select', `data-id="${escape(p.id)}"`, 'primary')}</article>`;
              })
              .join('')}</div>
<div class="button-row">${link('Add profile', 'profile')}${link('Manage profiles', 'manage-profiles')}</div>`
          : empty(
              'No profiles yet',
              'Create your first profile to start browsing.',
              link('Add profile', 'profile', {}, 'button primary')
            ))
      );
    },
    async 'manage-profiles'() {
      const profiles = await client.request('profiles');
      return (
        heading('Manage profiles', 'Choose the profile you want to change.') +
        (profiles.length
          ? `<div class="profile-cards">${profiles
              .map(function (p) {
                return `<article class="card">${avatar(p)}<h2>${escape(p.name)}</h2>${link(
                  'Edit profile',
                  'profile',
                  {
                    id: p.id
                  },
                  'button primary'
                )}${link('Preferences', 'preferences', {
                  id: p.id
                })}${button('Delete profile', 'profile-delete', `data-id="${escape(p.id)}" data-name="${escape(p.name)}"`, 'danger')}</article>`;
              })
              .join('')}</div>`
          : empty('No profiles yet', 'Add a profile for this account.')) +
        `<div class="button-row">${link('Add profile', 'profile')}${link('Done', 'profiles')}</div>`
      );
    },
    async profile(p) {
      const [choices, item] = await Promise.all([
        client.request('options'),
        p.id
          ? client.request('profile', {
              id: p.id
            })
          : Promise.resolve({
              name: '',
              age: 18,
              image: ''
            })
      ]);
      // The demo stores ages directly. The real API uses classification IDs.
      const ages = choices.ages.map(function (item) {
        const age = demoMode ? item : item.minimumAge;
        return [demoMode ? age : item.id, age === 0 ? 'All ages' : age + '+'];
      });
      const selectedAge = demoMode ? item.age : item.ageClassificationId || ages[ages.length - 1][0];
      const imageField = demoMode
        ? `<input type="hidden" name="image" value="${escape(item.image)}">` +
          field('Optional profile image', 'imageFile', '', 'file', 'accept="image/png,image/jpeg,image/webp"') +
          '<p class="muted">PNG, JPEG or WebP, up to 1 MB.</p>'
        : field('Profile image URL (optional)', 'image', item.image, 'url', 'maxlength="2048" placeholder="https://example.com/image.jpg"');
      return (
        heading(
          p.id ? 'Edit profile' : 'Create a profile',
          'Profile details and age category.'
        ) +
        form(
          'profile',
          `<input type="hidden" name="id" value="${escape(p.id || '')}">
<div class="profile-layout">
<div>
<div id="image-preview">${avatar(item)}</div>${imageField}
</div>
<div>` +
            field('Profile name', 'name', item.name, 'text', 'required maxlength="100"') +
            select('Age category', 'age', ages, selectedAge) +
            submit('Save profile', link('Cancel', 'manage-profiles')) +
            (p.id
              ? `<div class="button-row section">${link('Preferences', 'preferences', {
                  id: p.id
                })}${button('Delete profile', 'profile-delete', `data-id="${escape(p.id)}" data-name="${escape(item.name)}"`, 'danger')}</div>`
              : '') +
            '</div></div>',
          true
        )
      );
    },
    async preferences(p) {
      const id = p.id || (selectedProfile ? selectedProfile.id : '');
      if (!id) {
        go('profiles');
        return '';
      }
      const [profile, pref, choices] = await Promise.all([
        client.request('profile', {
          id
        }),
        client.request('preferences', {
          profileId: id
        }),
        client.request('options', { preferences: true })
      ]);
      const allowedAges = demoMode ? choices.ages : choices.ages
        .filter(function (age) {
          return age.minimumAge <= profile.age;
        })
        .map(function (age) {
          return [age.id, age.minimumAge === 0 ? 'All ages' : age.minimumAge + '+'];
        });
      return (
        heading('Profile preferences', `Choose what appears for ${profile.name}.`) +
        form(
          'preferences',
          `<input type="hidden" name="profileId" value="${escape(id)}">` +
            checks('Genres', 'genres', choices.genres, pref.genres) +
            select(
              'Content type',
              'type',
              [
                ['', 'Films and series'],
                ['film', 'Films'],
                ['series', 'Series']
              ],
              pref.type
            ) +
            `<div class="form-grid">` +
            select('Minimum age classification', 'minAge', allowedAges, pref.minAge) +
            select('Maximum age classification', 'maxAge', allowedAges, pref.maxAge) +
            '</div><br>' +
            checks(
              'Exclude viewing guidelines',
              'excluded',
              choices.guidelines,
              pref.excluded
            ) +
            '<div class="notice">The profile age category always limits available content.</div>' +
            submit('Save preferences', link('Cancel', 'manage-profiles')),
          true
        )
      );
    },
    async catalogue(p) {
      const pro = await requireProfile();
      if (!pro) {
        return '';
      }
      const [result, choices] = await Promise.all([
        client.request('catalogue', {
          ...p,
          profileId: pro.id
        }),
        client.request('options')
      ]);
      return (
        heading('Discover films and series', `Content available for ${pro.name}.`) +
        `<form data-form="filters" class="filters">${field('Search titles', 'query', p.query || '', 'search')}${select('Genre', 'genre', [['', 'All genres'], ...choices.genres], p.genre)}${select(
          'Type',
          'type',
          [
            ['', 'Films and series'],
            ['film', 'Films'],
            ['series', 'Series']
          ],
          p.type
        )}<button type="submit" class="primary">Apply filters</button>
</form>` +
        (result.items.length
          ? `<div class="cards">${result.items
              .map(function (t) {
                return card(t);
              })
              .join('')}</div>
<div class="pagination">${
              result.page > 1
                ? link('Previous page', 'catalogue', {
                    ...p,
                    page: result.page - 1
                  })
                : '<span></span>'
            }<span>Page ${result.page} of ${result.pageCount}</span>${
              result.page < result.pageCount
                ? link('Next page', 'catalogue', {
                    ...p,
                    page: result.page + 1
                  })
                : '<span></span>'
            }</div>`
          : empty(
              'No matching titles',
              'Try different filters. Profile age restrictions still apply.',
              link('Clear filters', 'catalogue')
            ))
      );
    },
    async title(p) {
      const pro = await requireProfile();
      if (!pro) {
        return '';
      }
      const [title, saved] = await Promise.all([
        client.request('title', {
          id: p.id,
          profileId: pro.id
        }),
        client.request('watchList', {
          profileId: pro.id
        })
      ]);
      let seasons = [];
      let episodes = [];
      let seasonId = p.season || '';
      if (title.type === 'series') {
        seasons = await client.request('seasons', {
          seriesId: title.id,
          profileId: pro.id
        });
        seasonId = seasons.some(function (s) {
          return s.id === seasonId;
        })
          ? seasonId
          : seasons.length > 0
            ? seasons[0].id
            : '';
        if (seasonId) {
          episodes = await client.request('episodes', {
            seasonId,
            profileId: pro.id
          });
        }
      }
      const isSaved = saved.some(function (t) {
        return t.id === title.id;
      });
      const firstEpisode = episodes[0];
      const playLink =
        title.type === 'film' || firstEpisode
          ? link(
              'Resume / Play',
              'player',
              {
                id: title.id,
                episode: firstEpisode ? firstEpisode.id : ''
              },
              'button primary'
            )
          : '';
      const episodeTable = episodes.length
        ? table(
            ['Episode', 'Description', 'Action'],
            episodes.map(function (e) {
              return row([
                escape(e.number + '. ' + e.name),
                escape(e.description),
                link(
                  'Play',
                  'player',
                  {
                    id: title.id,
                    episode: e.id
                  },
                  'button small'
                )
              ]);
            })
          )
        : empty('No available episodes', 'Episodes may be unavailable for this profile.');
      return (
        heading(title.type === 'series' ? 'Series details' : 'Film details') +
        `<div class="details-layout">
<div>${poster(title)}${link('Back to catalogue', 'catalogue')}</div>
<section>
<h2>${escape(title.name)}</h2>${tags([...title.genres, title.age === 0 ? 'All ages' : title.age + '+', ...title.guidelines, ...title.qualities])}<p>${escape(title.description)}</p>
<div class="button-row">${playLink}${button(isSaved ? 'Remove from watch list' : 'Add to watch list', isSaved ? 'watch-remove' : 'watch-add', `data-id="${escape(title.id)}"`)}</div>${
          title.type === 'series'
            ? `<section class="section">${
                seasons.length
                  ? select(
                      'Season',
                      'season',
                      seasons.map(function (s) {
                        return [
                          s.id,
                          'Season ' + s.number + (s.name ? ' · ' + s.name : '')
                        ];
                      }),
                      seasonId,
                      `data-navigation="title-season" data-title="${escape(title.id)}"`
                    )
                  : ''
              }${episodeTable}</section>`
            : '<div class="notice section">Playback quality is limited by both the title and your subscription.</div>'
        }</section>
</div>`
      );
    },
    async 'watch-list'() {
      const pro = await requireProfile();
      if (!pro) {
        return '';
      }
      const titles = await client.request('watchList', {
        profileId: pro.id
      });
      return (
        heading('Your watch list', `Titles saved for ${pro.name}.`) +
        (titles.length
          ? `<div class="cards">${titles
              .map(function (t) {
                return card(t, true);
              })
              .join('')}</div>
<p class="muted section">Fully watched titles leave this list automatically.</p>`
          : empty(
              'No saved titles',
              'Save something from the catalogue to watch later.',
              link('Browse catalogue', 'catalogue')
            ))
      );
    },
    async subscriptions() {
      const info = await client.request('subscription');
      return (
        heading('Your subscription', 'Choose the quality that suits you.') +
        `<div class="notice">
<strong>${info.current ? 'Current plan: ' + escape(info.current.plan) : 'No paid plan'}</strong>${info.trialEnds ? `<p>Trial ends ${date(info.trialEnds)}.</p>` : ''}</div>
<div class="plans">${info.plans
          .map(function (plan, i) {
            return `<article class="plan">
<h2>${plan.name}</h2>
<div class="price">${money(plan.price)} / month</div>
<span class="muted">Sample price for this demo</span>
<p>Allows ${['SD', 'SD and HD', 'SD, HD and UHD'][i]}, subject to title availability.</p>${button(info.current && info.current.plan === plan.name ? 'Current plan' : 'Choose ' + plan.name, 'subscribe', `data-plan="${plan.name}"${info.current && info.current.plan === plan.name ? ' disabled' : ''}`, 'primary')}</article>`;
          })
          .join('')}</div>
<p class="muted section">Plan selection and payment results are simulated. No real payment is made.</p>`
      );
    },
    async payments() {
      const records = await client.request('payments');
      return (
        heading(
          'Payment history',
          'Your monthly charges, discounts and payment status.'
        ) +
        (records.length
          ? table(
              ['Payment date', 'Amount', 'Discount', 'Status'],
              records.map(function (p) {
                return row([
                  date(p.date),
                  money(p.amount),
                  money(p.discount),
                  `<span class="status">${escape(p.status)}</span>`
                ]);
              })
            )
          : empty('No payment records', 'This account has no demo payments yet.')) +
        link('View subscription', 'subscriptions') +
        '<p class="muted section">All amounts and records here are sample data.</p>'
      );
    },
    async invitations() {
      const invites = await client.request('invitations');
      const session = client.session();
      const share = invites.find(function (i) {
        return i.inviterId === session.accountId && !i.inviteeId;
      });
      const shareUrl = share
        ? location.href.split('#')[0] +
          url('register', {
            invite: share.code
          })
        : '';
      return (
        heading('Invite a friend', 'Share an invitation and track its status.') +
        (shareUrl
          ? field('Your invitation link', 'shareLink', shareUrl, 'text', 'readonly')
          : '<p>Generate a link to invite someone to StreamFlix.</p>') +
        button('Get invitation link', 'invite-create', '', 'primary') +
        `<section class="section">
<h2>Your invitation and discount status</h2>${
          invites.length
            ? table(
                ['Invitation', 'Status', 'Discount validity'],
                invites.map(function (i) {
                  return row([
                    escape(i.code),
                    escape(i.status),
                    i.ends ? date(i.ends) : 'Not active'
                  ]);
                })
              )
            : empty('No invitations yet', 'Create your first invitation above.')
        }</section>
<p class="muted">Linking an invitation alone does not activate a discount. Paid eligibility is simulated; final offer terms remain to be agreed.</p>`
      );
    },
    async player(p) {
      const pro = await requireProfile();
      if (!pro) {
        return '';
      }
      const context = await client.request('playback', {
        profileId: pro.id,
        titleId: p.id,
        episodeId: p.episode || ''
      });
      player = {
        key: location.hash,
        profileId: pro.id,
        titleId: p.id,
        episodeId: p.episode || '',
        context,
        position: context.viewing ? context.viewing.position : 0,
        watched: 0,
        quality: context.qualities[context.qualities.length - 1],
        autoplay: p.autoplay === '1',
        session: null,
        timer: null
      };
      return (
        heading(
          'Now watching',
          context.title.name +
            (context.title.type === 'series' ? ' · ' + context.playable.name : '')
        ) +
        `<div class="player-layout">
<div>
<div class="player-placeholder">
<strong>${escape(context.playable.name)}</strong>
<p>PLAYER PLACEHOLDER</p>
<p>No video is streamed. Play advances the demonstration clock.</p>
</div>
<div class="player-controls">
<label for="position">Playback position</label>
<input id="position" type="range" min="0" max="${context.playable.duration}" value="${player.position}">
<div class="time-row">
<span id="current-time">${duration(player.position)}</span>
<span>${duration(context.playable.duration)}</span>
</div>
<div class="button-row">${button('Play', 'play-toggle', '', 'primary')}<span id="save-status" role="status">Ready to resume</span>
</div>
</div>
</div>
<aside class="player-side">${select('Quality', 'quality', context.qualities, player.quality)}<label>
<input type="checkbox" id="autoplay"${player.autoplay ? ' checked' : ''}> Autoplay next episode</label>
<div class="button-row section">${context.next ? button('Next episode', 'next-episode') : ''}${button('Mark complete', 'play-complete')}${button('Save & return', 'player-return', '', 'primary')}</div>
<p class="muted section">Progress is separate for each profile.</p>
</aside>
</div>`
      );
    },
    async manager(p) {
      const all = await client.request('managerTitles');
      const query = p.query || '';
      const titles = all.filter(function (t) {
        return t.name.toLowerCase().includes(query.toLowerCase());
      });
      return (
        heading('Manage catalogue', 'Content manager workspace') +
        `<div class="button-row spread">
<form data-form="manager-search" class="button-row">${field('Find a title', 'query', query, 'search')}<button type="submit">Search</button>
</form>${link('Add film / series', 'manager-title', {}, 'button primary')}</div>` +
        (titles.length
          ? table(
              ['Title', 'Type', 'Age', 'Actions'],
              titles.map(function (t) {
                return row([
                  escape(t.name),
                  escape(t.type),
                  String(t.age),
                  `<div class="button-row">${link(
                    'Edit',
                    'manager-title',
                    {
                      id: t.id
                    },
                    'button small'
                  )}${
                    t.type === 'series'
                      ? link(
                          'Episodes',
                          'manager-episodes',
                          {
                            series: t.id
                          },
                          'button small'
                        )
                      : ''
                  }${button('Remove from catalogue', 'title-remove', `data-id="${escape(t.id)}" data-name="${escape(t.name)}"`, 'small danger')}</div>`
                ]);
              })
            )
          : empty('No matching titles', 'Add a title or change your search.'))
      );
    },
    async 'manager-title'(p) {
      const [choices, item] = await Promise.all([
        client.request('options'),
        p.id
          ? client.request('managerTitle', {
              id: p.id
            })
          : Promise.resolve({
              name: '',
              type: 'film',
              description: '',
              genres: [],
              age: 0,
              guidelines: [],
              qualities: ['SD'],
              duration: 5400
            })
      ]);
      return (
        heading(
          p.id ? 'Edit title' : 'Add a title',
          'Save catalogue information and available qualities.'
        ) +
        form(
          'title',
          `<input type="hidden" name="id" value="${escape(p.id || '')}">
<div class="form-grid">` +
            field('Title name', 'name', item.name, 'text', 'required') +
            select(
              'Type',
              'type',
              [
                ['film', 'Film'],
                ['series', 'Series']
              ],
              item.type,
              'data-title-type'
            ) +
            `<div class="field span-two">
<label for="description">Description</label>
<textarea id="description" name="description" required>${escape(item.description)}</textarea>
</div>` +
            select('Age classification', 'age', choices.ages, item.age) +
            `<div data-film-duration${item.type === 'series' ? ' hidden' : ''}>${field('Duration (seconds, films only)', 'duration', item.duration, 'number', 'min="1"')}</div>
</div>
<br>` +
            checks('Genres', 'genres', choices.genres, item.genres) +
            checks(
              'Viewing guidelines',
              'guidelines',
              choices.guidelines,
              item.guidelines
            ) +
            checks(
              'Available qualities',
              'qualities',
              choices.qualities,
              item.qualities
            ) +
            submit('Save title', link('Cancel', 'manager')),
          true
        )
      );
    },
    async 'manager-episodes'(p) {
      const titles = (await client.request('managerTitles')).filter(function (t) {
        return t.type === 'series';
      });
      if (!titles.length) {
        return (
          heading('Manage seasons and episodes') +
          empty(
            'No series yet',
            'Add a series before managing seasons.',
            link('Add a series', 'manager-title')
          )
        );
      }
      const series =
        titles.find(function (t) {
          return t.id === p.series;
        }) || titles[0];
      const seasons = await client.request('seasons', {
        seriesId: series.id
      });
      const season =
        seasons.find(function (s) {
          return s.id === p.season;
        }) || seasons[0];
      const episodes = season
        ? await client.request('episodes', {
            seasonId: season.id
          })
        : [];
      return (
        heading('Manage seasons and episodes', series.name) +
        `<div class="form-grid">${select(
          'Series',
          'series',
          titles.map(function (t) {
            return [t.id, t.name];
          }),
          series.id,
          'data-navigation="manager-series"'
        )}${select(
          'Season',
          'season',
          seasons.length
            ? seasons.map(function (s) {
                return [s.id, 'Season ' + s.number];
              })
            : [['', 'No seasons']],
          season ? season.id : '',
          `data-navigation="manager-season" data-series="${escape(series.id)}"`
        )}</div>
<div class="button-row section">${link(
          'Add season',
          'manager-season',
          {
            series: series.id
          },
          'button primary'
        )}${
          season
            ? link('Edit season', 'manager-season', {
                id: season.id,
                series: series.id
              }) +
              button(
                'Remove from catalogue',
                'season-remove',
                `data-id="${escape(season.id)}" data-name="Season ${season.number}" data-series="${escape(series.id)}"`,
                'danger'
              ) +
              link(
                'Add episode',
                'manager-episode',
                {
                  season: season.id,
                  series: series.id
                },
                'button primary'
              )
            : ''
        }</div>` +
        (episodes.length
          ? table(
              ['Episode', 'Title', 'Quality', 'Actions'],
              episodes.map(function (e) {
                return row([
                  String(e.number),
                  escape(e.name),
                  escape(e.qualities.join('/')),
                  `<div class="button-row">${link(
                    'Edit',
                    'manager-episode',
                    {
                      id: e.id,
                      season: season.id,
                      series: series.id
                    },
                    'button small'
                  )}${button('Remove from catalogue', 'episode-remove', `data-id="${escape(e.id)}" data-name="${escape(e.name)}" data-series="${escape(series.id)}" data-season="${escape(season.id)}"`, 'small danger')}</div>`
                ]);
              })
            )
          : empty(
              'No episodes yet',
              season ? 'Add the first episode to this season.' : 'Create a season first.'
            ))
      );
    },
    async 'manager-season'(p) {
      const parent = await client.request('managerTitle', {
        id: p.series
      });
      const item = p.id
        ? await client.request('season', {
            id: p.id
          })
        : {
            number: 1,
            name: ''
          };
      return (
        heading(
          p.id ? 'Edit season' : 'Add a season',
          'Parent series is retained from the catalogue.'
        ) +
        form(
          'season',
          `<input type="hidden" name="id" value="${escape(p.id || '')}">
<input type="hidden" name="seriesId" value="${escape(p.series)}">` +
            field('Parent series', 'parent', parent.name, 'text', 'readonly') +
            field(
              'Season number',
              'number',
              item.number,
              'number',
              'required min="1" step="1"'
            ) +
            field('Season title (optional)', 'name', item.name) +
            submit(
              'Save season',
              link('Cancel', 'manager-episodes', {
                series: p.series
              })
            ),
          true
        )
      );
    },
    async 'manager-episode'(p) {
      const [choices, season, item] = await Promise.all([
        client.request('options'),
        client.request('season', {
          id: p.season
        }),
        p.id
          ? client.request('managerEpisode', {
              id: p.id
            })
          : Promise.resolve({
              number: 1,
              name: '',
              description: '',
              age: 0,
              guidelines: [],
              qualities: ['SD'],
              duration: 1800
            })
      ]);
      const series = await client.request('managerTitle', {
        id: season.seriesId
      });
      return (
        heading(
          p.id ? 'Edit episode' : 'Add an episode',
          `${series.name} / Season ${season.number}`
        ) +
        form(
          'episode',
          `<input type="hidden" name="id" value="${escape(p.id || '')}">
<input type="hidden" name="seasonId" value="${escape(season.id)}">
<input type="hidden" name="seriesId" value="${escape(season.seriesId)}">
<div class="form-grid">` +
            field(
              'Episode number',
              'number',
              item.number,
              'number',
              'required min="1" step="1"'
            ) +
            field('Episode title', 'name', item.name, 'text', 'required') +
            `<div class="field span-two">
<label for="description">Description</label>
<textarea name="description" id="description" required>${escape(item.description)}</textarea>
</div>` +
            select('Age classification', 'age', choices.ages, item.age) +
            field(
              'Duration (seconds)',
              'duration',
              item.duration,
              'number',
              'required min="1"'
            ) +
            '</div><br>' +
            checks(
              'Viewing guidelines',
              'guidelines',
              choices.guidelines,
              item.guidelines
            ) +
            checks(
              'Available qualities',
              'qualities',
              choices.qualities,
              item.qualities
            ) +
            submit(
              'Save episode',
              link('Cancel', 'manager-episodes', {
                series: season.seriesId,
                season: season.id
              })
            ),
          true
        )
      );
    },
    async metadata(p) {
      const choices = await client.request('options');
      const group = p.group === 'guidelines' ? 'guidelines' : 'genres';
      return (
        heading(
          'Manage catalogue metadata',
          'Genres and viewing guidelines; fixed choices stay on title forms.'
        ) +
        `<div class="button-row spread">${select(
          'Editable metadata group',
          'group',
          [
            ['genres', 'Genres'],
            ['guidelines', 'Viewing guidelines']
          ],
          group,
          'data-navigation="metadata-group"'
        )}${link(
          'Add value',
          'metadata-form',
          {
            group
          },
          'button primary'
        )}</div>` +
        table(
          ['Value', 'Actions'],
          choices[group].map(function (name) {
            return row([
              escape(name),
              `<div class="button-row">${link(
                'Edit',
                'metadata-form',
                {
                  group,
                  name
                },
                'button small'
              )}${button('Remove value', 'metadata-remove', `data-group="${group}" data-name="${escape(name)}"`, 'small danger')}</div>`
            ]);
          })
        ) +
        '<p>Fixed age classifications and SD/HD/UHD remain reference choices on title and episode forms.</p>'
      );
    },
    async 'metadata-form'(p) {
      const group = p.group === 'guidelines' ? 'guidelines' : 'genres';
      return (
        heading(
          p.name ? 'Edit metadata' : 'Add metadata',
          'Editable genre or viewing-guideline value.'
        ) +
        form(
          'metadata',
          `<input type="hidden" name="group" value="${group}">
<input type="hidden" name="original" value="${escape(p.name || '')}">` +
            field(
              'Metadata group',
              'groupLabel',
              group === 'genres' ? 'Genre' : 'Viewing guideline',
              'text',
              'readonly'
            ) +
            field('Label', 'name', p.name || '', 'text', 'required') +
            submit(
              'Save value',
              link('Cancel', 'metadata', {
                group
              })
            ),
          true
        )
      );
    }
  };
  function avatar(profile) {
    return `<div class="avatar">${profile.image ? `<img src="${escape(profile.image)}" alt="${escape(profile.name || 'Profile image')}">` : '<span aria-hidden="true">' + escape((profile.name || '?').slice(0, 1).toUpperCase()) + '</span>'}</div>`;
  }
  const guestRoutes = new Set([
    'login',
    'register',
    'check-email',
    'verify',
    'forgot-password',
    'reset-password',
    'recovery-sent'
  ]);
  const managerRoutes = new Set([
    'manager',
    'manager-title',
    'manager-episodes',
    'manager-season',
    'manager-episode',
    'metadata',
    'metadata-form'
  ]);
  // A URL such as #profile?id=adult selects the screen and its parameters.
  // revision stops an old, slow request from replacing a newer screen.
  async function render() {
    const r = getRoute();
    const current = ++revision;
    if (player && player.key !== r.hash) {
      try {
        await savePlayback();
        clearInterval(player.timer);
        player = null;
      } catch (e) {
        location.hash = player.key;
        toast(
          'Progress could not be saved. Stay on the player and retry. ' + e.message,
          true
        );
        return;
      }
    }
    const session = client.session();
    if (!session && !guestRoutes.has(r.name)) {
      go('login');
      toast('Log in to continue.', true);
      return;
    }
    if (session && managerRoutes.has(r.name) && session.role !== 'manager') {
      main.innerHTML =
        heading('Not permitted') +
        empty(
          'Content manager access required',
          'This account cannot change catalogue data.',
          link('Back to profiles', 'profiles')
        );
      navigation(r.name);
      return;
    }
    if (
      session &&
      session.role === 'manager' &&
      !managerRoutes.has(r.name) &&
      !guestRoutes.has(r.name)
    ) {
      go('manager');
      return;
    }
    navigation(r.name);
    main.setAttribute('aria-busy', 'true');
    main.innerHTML = '<div class="loading" role="status">Loading...</div>';
    try {
      const view = views[r.name];
      if (!view) {
        throw new Error('This page could not be found.');
      }
      const html = await view(r.p);
      if (current !== revision) {
        return;
      }
      main.innerHTML = html;
      document.title =
        (main.querySelector('h1') ? main.querySelector('h1').textContent : 'StreamFlix') +
        ' · StreamFlix';
      navigation(r.name);
      if (r.name === 'player' && r.p.autoplay === '1' && player) {
        await togglePlay();
      }
    } catch (e) {
      if (current !== revision) {
        return;
      }
      const action =
        e.code === 'AUTH' || e.status === 401
          ? link('Log in', 'login')
          : e.code === 'NOT_CONNECTED'
            ? link('Log in', 'login')
            : button('Retry', 'retry', '', 'primary');
      main.innerHTML =
        heading(
          e.code === 'NOT_CONNECTED' ? 'Coming next' :
          e.code === 'FORBIDDEN' || e.status === 403 ? 'Not permitted' : 'We could not open this page'
        ) + empty(e.code === 'NOT_CONNECTED' ? 'More screens will be connected next' : 'Please try again', e.message, action);
      navigation(r.name);
    } finally {
      if (current === revision) {
        main.removeAttribute('aria-busy');
        main.focus({
          preventScroll: true
        });
      }
    }
  }
  async function ensureViewing() {
    if (!player.session) {
      player.session = await client.request('startViewing', {
        profileId: player.profileId,
        titleId: player.titleId,
        episodeId: player.episodeId,
        quality: player.quality,
        autoplay: player.autoplay
      });
    }
  }
  // Save before pausing or leaving. A real API request may fail, so callers
  // wait for this function instead of immediately claiming progress was saved.
  async function savePlayback() {
    if (!player || !player.session) {
      return;
    }
    const record = await client.request('saveViewing', {
      id: player.session.id,
      position: player.position,
      watchedDuration: player.watched,
      autoplay: player.autoplay
    });
    const status = document.getElementById('save-status');
    if (status) {
      status.textContent = 'Progress saved';
    }
    return record;
  }
  function updatePlayer() {
    const slider = document.getElementById('position');
    const time = document.getElementById('current-time');
    if (slider) {
      slider.value = player.position;
    }
    if (time) {
      time.textContent = duration(player.position);
    }
  }
  async function nextEpisode(automatic = false) {
    const next = player ? player.context.next : null;
    if (!next) {
      return;
    }
    await savePlayback();
    const titleId = player.titleId;
    clearInterval(player.timer);
    player = null;
    go('player', {
      id: titleId,
      episode: next.id,
      autoplay: automatic ? '1' : ''
    });
  }
  async function togglePlay() {
    if (!player) {
      return;
    }
    await ensureViewing();
    const control = document.querySelector('[data-action="play-toggle"]');
    if (player.timer) {
      clearInterval(player.timer);
      player.timer = null;
      control.textContent = 'Play';
      await savePlayback();
      return;
    }
    if (player.position >= player.context.playable.duration) {
      player.position = 0;
    }
    control.textContent = 'Pause';
    player.timer = setInterval(async function () {
      if (!player) {
        return;
      }
      player.position = Math.min(player.position + 1, player.context.playable.duration);
      player.watched++;
      updatePlayer();
      if (player.position >= player.context.playable.duration) {
        clearInterval(player.timer);
        player.timer = null;
        control.textContent = 'Play';
        try {
          await savePlayback();
          if (player.autoplay && player.context.next) {
            await nextEpisode(true);
          }
        } catch (e) {
          toast(e.message, true);
        }
      }
    }, 1000);
  }
  async function linkPendingInvitation() {
    if (!pendingInvitation) {
      return;
    }
    try {
      await client.request('linkInvitation', {
        code: pendingInvitation
      });
      rememberInvitation('');
      invitationFeedback =
        'Your invitation has been linked. Referral eligibility starts with a paid subscription.';
    } catch (e) {
      invitationFeedback = 'Could not link the invitation: ' + e.message;
    }
  }

  // The screens are replaced when navigating. One listener on document can
  // still handle their forms by reading the form's data-form attribute.
  document.addEventListener('submit', async function (event) {
    const f = event.target.closest('form[data-form]');
    if (!f) {
      return;
    }
    event.preventDefault();
    if (!f.reportValidity()) {
      return;
    }
    const data = new FormData(f);
    const p = {};
    data.forEach(function (value, name) {
      p[name] = value;
    });
    const kind = f.dataset.form;
    for (const key of ['genres', 'guidelines', 'qualities', 'excluded'])
      if (f.querySelector(`[name="${key}"]`)) {
        p[key] = data.getAll(key);
      }
    const submitter = f.querySelector('[type="submit"]');
    if (submitter) {
      submitter.disabled = true;
    }
    const alert = f.querySelector('[role="alert"]');
    if (alert) {
      alert.hidden = true;
    }
    try {
      if (kind === 'register' || kind === 'reset-password') {
        if (p.password !== p.confirm) {
          throw new Error('The passwords do not match.');
        }
      }
      if (kind === 'login') {
        selectedProfile = null;
        const session = await client.request('login', p);
        if (session.role === 'member') {
          await linkPendingInvitation();
        }
        go(session.role === 'manager' ? 'manager' : 'profiles');
      } else if (kind === 'register') {
        const result = await client.request('register', p);
        go('check-email', {
          email: result.email
        });
      } else if (kind === 'recovery') {
        await client.request('recovery', p);
        go('recovery-sent');
      } else if (kind === 'reset-password') {
        await client.request('resetPassword', p);
        toast('Password updated. Log in using your new password.');
        go('login');
      } else if (kind === 'profile') {
        const saved = await client.request('saveProfile', p);
        if (!demoMode && selectedProfile && selectedProfile.id === saved.id) {
          selectedProfile = saved;
        }
        toast('Profile saved.');
        go('manage-profiles');
      } else if (kind === 'preferences') {
        await client.request('savePreferences', p);
        toast('Preferences saved.');
        go('manage-profiles');
      } else if (kind === 'filters') {
        go('catalogue', {
          query: p.query,
          genre: p.genre,
          type: p.type
        });
      } else if (kind === 'manager-search') {
        go('manager', {
          query: p.query
        });
      } else if (kind === 'title') {
        await client.request('saveTitle', p);
        toast('Title saved.');
        go('manager');
      } else if (kind === 'season') {
        await client.request('saveSeason', p);
        toast('Season saved.');
        go('manager-episodes', {
          series: p.seriesId
        });
      } else if (kind === 'episode') {
        await client.request('saveEpisode', p);
        toast('Episode saved.');
        go('manager-episodes', {
          series: p.seriesId,
          season: p.seasonId
        });
      } else if (kind === 'metadata') {
        await client.request('saveMetadata', p);
        toast('Metadata saved.');
        go('metadata', {
          group: p.group
        });
      }
    } catch (e) {
      setError(f, e);
    } finally {
      if (submitter && submitter.isConnected) {
        submitter.disabled = false;
      }
    }
  });

  // data-action connects a button to the matching action below. Error messages
  // are shown only when the requested action fails; there are no preview buttons.
  document.addEventListener('click', async function (event) {
    const el = event.target.closest('[data-action]');
    if (!el || el.disabled) {
      return;
    }
    const a = el.dataset.action;
    el.disabled = true;
    try {
      if (a === 'retry') {
        await render();
      } else if (a === 'logout') {
        if (player) {
          clearInterval(player.timer);
        }
        try {
          await savePlayback();
        } catch (error) {
          // A failed progress update should never prevent sign-out.
          console.warn('Could not save playback before signing out.', error);
        }
        player = null;
        try {
          await client.signOut();
        } catch (error) {
          console.warn('Could not confirm sign-out on the server.', error);
        }
        selectedProfile = null;
        invitationFeedback = '';
        notification.hidden = true;
        go('login');
      } else if (a === 'profile-select') {
        selectedProfile = await client.request('profile', {
          id: el.dataset.id
        });
        invitationFeedback = '';
        if (demoMode) {
          go('catalogue');
        } else {
          // Keep the selected profile in memory until the catalogue is connected.
          toast('Profile selected: ' + selectedProfile.name + '.');
          await render();
        }
      } else if (a === 'profile-delete') {
        openModal(
          'Delete ' + el.dataset.name + '?',
          '<p>This will permanently remove the profile, preferences, watch list and viewing history. Other profiles will be kept.</p>',
          async function () {
            await client.request('deleteProfile', {
              id: el.dataset.id
            });
            if (selectedProfile && selectedProfile.id === el.dataset.id) {
              selectedProfile = null;
            }
            toast('Profile deleted.');
            go('manage-profiles');
          },
          'Delete profile'
        );
      } else if (a === 'watch-add' || a === 'watch-remove') {
        const pro = await requireProfile();
        if (pro) {
          await client.request(a === 'watch-add' ? 'saveWatchList' : 'removeWatchList', {
            profileId: pro.id,
            titleId: el.dataset.id
          });
          toast(
            a === 'watch-add'
              ? 'Added to your watch list.'
              : 'Removed from your watch list.'
          );
          await render();
        }
      } else if (a === 'subscribe') {
        openModal(
          'Choose ' + el.dataset.plan + '?',
          '<p>Confirm this subscription choice. Your plan and payment information will be updated.</p>',
          async function () {
            await client.request('subscribe', {
              plan: el.dataset.plan
            });
            toast('Subscription updated.');
            await render();
          },
          'Choose plan'
        );
      } else if (a === 'invite-create') {
        await client.request('createInvitation');
        await render();
      } else if (a === 'invite-retry') {
        await linkPendingInvitation();
        await render();
      } else if (
        a === 'title-remove' ||
        a === 'season-remove' ||
        a === 'episode-remove'
      ) {
        const method = {
          'title-remove': 'removeTitle',
          'season-remove': 'removeSeason',
          'episode-remove': 'removeEpisode'
        }[a];
        openModal(
          'Remove ' + el.dataset.name + ' from catalogue?',
          '<p>Confirm removal of this item. Related-data conflicts will be shown before completing the action.</p>',
          async function () {
            await client.request(method, {
              id: el.dataset.id
            });
            toast('Removed from catalogue.');
            if (a === 'title-remove') {
              go('manager');
            } else {
              go('manager-episodes', {
                series: el.dataset.series,
                season: a === 'episode-remove' ? el.dataset.season : ''
              });
            }
          },
          'Remove from catalogue'
        );
      } else if (a === 'metadata-remove') {
        openModal(
          'Remove ' + el.dataset.name + '?',
          '<p>A referenced value cannot be removed. Related titles will not be deleted.</p>',
          async function () {
            await client.request('removeMetadata', {
              group: el.dataset.group,
              name: el.dataset.name
            });
            toast('Value removed.');
            await render();
          },
          'Remove value'
        );
      } else if (a === 'modal-close') {
        modal.close();
        modalConfirm = null;
      } else if (a === 'modal-confirm' && modalConfirm) {
        const fn = modalConfirm;
        try {
          await fn();
          modal.close();
          modalConfirm = null;
        } catch (e) {
          setError(modal, e);
        }
      } else if (a === 'play-toggle') {
        await togglePlay();
      } else if (a === 'play-complete' && player) {
        await ensureViewing();
        clearInterval(player.timer);
        player.timer = null;
        player.position = player.context.playable.duration;
        player.watched = Math.max(player.watched, player.position);
        updatePlayer();
        await savePlayback();
        document.querySelector('[data-action="play-toggle"]').textContent = 'Play';
        toast('Marked complete.');
      } else if (a === 'next-episode') {
        await nextEpisode(false);
      } else if (a === 'player-return' && player) {
        await savePlayback();
        go('title', {
          id: player.titleId
        });
      }
    } catch (e) {
      toast(e.message, true);
    } finally {
      if (el.isConnected) {
        el.disabled = false;
      }
    }
  });
  document.querySelector('.skip-link').addEventListener('click', function (event) {
    event.preventDefault();
    main.focus();
  });
  document.addEventListener('change', async function (event) {
    const el = event.target;
    const nav = el.dataset.navigation;
    if (nav === 'title-season') {
      go('title', {
        id: el.dataset.title,
        season: el.value
      });
    }
    if (nav === 'manager-series') {
      go('manager-episodes', {
        series: el.value
      });
    }
    if (nav === 'manager-season') {
      go('manager-episodes', {
        series: el.dataset.series,
        season: el.value
      });
    }
    if (nav === 'metadata-group') {
      go('metadata', {
        group: el.value
      });
    }
    if (el.matches('[data-title-type]')) {
      document.querySelector('[data-film-duration]').hidden = el.value === 'series';
    }
    if (el.id === 'autoplay' && player) {
      player.autoplay = el.checked;
    }
    if (el.id === 'quality' && player) {
      try {
        await savePlayback();
        player.quality = el.value;
        player.session = null;
        player.watched = 0;
      } catch (e) {
        toast(e.message, true);
      }
    }
    if (el.name === 'imageFile' && el.files[0]) {
      const file = el.files[0];
      if (
        file.size > 1024 * 1024 ||
        !['image/png', 'image/jpeg', 'image/webp'].includes(file.type)
      ) {
        el.value = '';
        setError(
          el.form,
          new Error('Choose a PNG, JPEG or WebP image smaller than 1 MB.')
        );
        return;
      }
      const reader = new FileReader();
      reader.onload = function () {
        el.form.elements.image.value = reader.result;
        document.getElementById('image-preview').innerHTML = avatar({
          name: el.form.elements.name.value,
          image: reader.result
        });
      };
      reader.readAsDataURL(file);
    }
  });
  document.addEventListener('input', function (event) {
    if (event.target.id === 'position' && player) {
      player.position = Number(event.target.value);
      updatePlayer();
    }
  });
  window.addEventListener('hashchange', function () {
    notification.hidden = true;
    render();
  });
  modal.addEventListener('close', function () {
    modalConfirm = null;
  });
  render();
})();
