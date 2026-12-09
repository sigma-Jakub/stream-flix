/* In-memory demonstration adapter. No HTTP routes or production authentication.
   Replace this adapter with the real API client when its contract is available. */
(function (root) {
  'use strict';

  // Give an ordinary Error a short code so forms can recognise the problem.
  function DemoError(message, code = 'VALIDATION') {
    const error = new Error(message);
    error.name = 'DemoError';
    error.code = code;
    return error;
  }
  function clone(value) {
    return value == null ? value : structuredClone(value);
  }
  function id() {
    return root.crypto.randomUUID();
  }
  function now() {
    return Date.now();
  }
  const day = 86400000;
  function required(value, label) {
    if (!String(value === null || value === undefined ? '' : value).trim()) {
      throw new DemoError(`${label} is required.`);
    }
    return String(value).trim();
  }
  function fail(message, code) {
    throw new DemoError(message, code);
  }
  const samplePrices = {
    SD: 4.99,
    HD: 7.99,
    UHD: 10.99
  }; // Demo values, not agreed course business rules.
  function createClient(options = {}) {
    let data;
    let session = null;
    let inbox;
    let passwords;
    let failedAttempts;
    let blockedUntil;
    let failNext = false;
    let passwordServiceDown = false;
    const latency = options.latency === undefined ? 70 : options.latency;
    function reset() {
      // This sample data stays in memory. Refreshing the page starts over.
      session = null;
      inbox = [];
      failNext = false;
      passwordServiceDown = false;
      // Map stores values under a key, such as an account ID. These passwords
      // are sample values in memory only, never production authentication.
      passwords = new Map([
        ['viewer', 'Demo123!'],
        ['manager', 'Demo123!'],
        ['friend', 'Demo123!']
      ]);
      failedAttempts = new Map();
      blockedUntil = new Map();
      data = {
        accounts: [
          {
            id: 'viewer',
            email: 'viewer@example.test',
            role: 'member',
            verified: true,
            trialEnds: now() + 7 * day
          },
          {
            id: 'manager',
            email: 'manager@example.test',
            role: 'manager',
            verified: true
          },
          {
            id: 'friend',
            email: 'friend@example.test',
            role: 'member',
            verified: true,
            trialEnds: now() + 7 * day
          }
        ],
        profiles: [
          {
            id: 'adult',
            accountId: 'viewer',
            name: 'Main profile',
            age: 18,
            image: '',
            preferences: null
          },
          {
            id: 'child',
            accountId: 'viewer',
            name: 'Family profile',
            age: 9,
            image: '',
            preferences: null
          },
          {
            id: 'other',
            accountId: 'friend',
            name: 'Other household',
            age: 18,
            image: '',
            preferences: null
          }
        ],
        metadata: {
          genres: ['Drama', 'Comedy', 'Adventure', 'Documentary'],
          guidelines: ['Violence', 'Fear', 'Coarse language'],
          ages: [0, 6, 9, 12, 16, 18],
          qualities: ['SD', 'HD', 'UHD']
        },
        titles: [],
        seasons: [],
        episodes: [],
        viewings: [],
        watchList: [
          {
            profileId: 'adult',
            titleId: 't1'
          },
          {
            profileId: 'adult',
            titleId: 't3'
          }
        ],
        subscriptions: [
          {
            accountId: 'viewer',
            plan: 'HD'
          }
        ],
        payments: [
          {
            id: 'pay1',
            accountId: 'viewer',
            date: new Date(now() - 30 * day).toISOString(),
            amount: 7.99,
            discount: 0,
            status: 'paid'
          },
          {
            id: 'pay2',
            accountId: 'viewer',
            date: new Date().toISOString(),
            amount: 7.99,
            discount: 0,
            status: 'open'
          }
        ],
        invitations: [
          {
            id: 'invite-seed',
            code: 'FRIEND',
            inviterId: 'friend',
            inviteeId: null,
            status: 'available'
          }
        ],
        benefits: []
      };
      const names = [
        'The Quiet Coast',
        'Small Adventures',
        'Beyond the Valley',
        'A Place to Begin',
        'Night Signals',
        'Wild Horizons',
        'Sunday Stories',
        'Under the Surface',
        'The Long Way Home',
        'Hidden Streets',
        'Bright Ideas',
        'Across the Seasons'
      ];
      names.forEach(function (name, i) {
        const type = i % 3 === 1 ? 'series' : 'film';
        data.titles.push({
          id: `t${i + 1}`,
          name,
          type,
          description: `${name} is sample catalogue content for the StreamFlix frontend demonstration.`,
          genres: [data.metadata.genres[i % 4]],
          age: [0, 6, 12, 9, 16, 0, 6, 12, 18, 9, 0, 16][i],
          guidelines: i % 4 === 0 ? ['Fear'] : [],
          qualities: i % 3 === 0 ? ['SD', 'HD'] : ['SD', 'HD', 'UHD'],
          duration: 5400,
          published: true
        });
        if (type === 'series') {
          for (let season = 1; season <= 2; season++) {
            const seasonId = `s${i + 1}-${season}`;
            data.seasons.push({
              id: seasonId,
              seriesId: `t${i + 1}`,
              number: season,
              name: ''
            });
            for (let n = 1; n <= 3; n++)
              data.episodes.push({
                id: `e${i + 1}-${season}-${n}`,
                seasonId,
                number: n,
                name: `Episode ${n}`,
                description: 'Sample episode description.',
                age: 6,
                guidelines: [],
                qualities: ['SD', 'HD'],
                duration: 1800
              });
          }
        }
      });
    }
    reset();
    // These checks model the intended behaviour for the sample data only.
    // The real API must check authentication and ownership independently.
    function account() {
      if (!session) {
        fail('Your session has ended. Log in to continue.', 'AUTH');
      }
      return (
        data.accounts.find(function (a) {
          return a.id === session.accountId;
        }) || fail('Account unavailable.', 'AUTH')
      );
    }
    function manager() {
      const a = account();
      if (a.role !== 'manager') {
        fail('You do not have permission for this action.', 'FORBIDDEN');
      }
      return a;
    }
    function profile(profileId) {
      const a = account();
      const p = data.profiles.find(function (p) {
        return p.id === profileId;
      });
      if (!p || p.accountId !== a.id) {
        fail('This profile is not available to your account.', 'FORBIDDEN');
      }
      return p;
    }
    function findTitle(titleId) {
      return (
        data.titles.find(function (t) {
          return t.id === titleId && t.published;
        }) || fail('This title is no longer available.', 'NOT_FOUND')
      );
    }
    function permitted(p, title) {
      // Personal preferences can hide more titles, but never override age limits.
      if (title.age > p.age) {
        return false;
      }
      const f = p.preferences;
      if (!f) {
        return true;
      }
      return (
        (!f.type || title.type === f.type) &&
        (!f.genres.length ||
          title.genres.some(function (g) {
            return f.genres.includes(g);
          })) &&
        title.age >= f.minAge &&
        title.age <= f.maxAge &&
        !title.guidelines.some(function (g) {
          return f.excluded.includes(g);
        })
      );
    }
    function userTitle(profileId, titleId) {
      const p = profile(profileId);
      const title = findTitle(titleId);
      if (!permitted(p, title)) {
        fail('This title is not permitted for this profile.', 'FORBIDDEN');
      }
      return title;
    }
    function preferences(p) {
      return (
        p.preferences || {
          genres: [],
          type: '',
          minAge: 0,
          maxAge: 18,
          excluded: []
        }
      );
    }
    function passwordCheck(password) {
      // This is a tiny sample list, not a call to a leaked-password service.
      if (passwordServiceDown) {
        fail(
          'We could not check this password right now. It was not saved. Try again.',
          'SERVICE'
        );
      }
      if (
        ['password', 'password123', '12345678', 'qwerty123'].includes(
          password.toLowerCase()
        )
      ) {
        fail(
          'This password has appeared in a data leak. Choose another password.',
          'LEAKED_PASSWORD'
        );
      }
      if (password.length < 8) {
        fail('Use at least eight characters for this demo password.');
      }
    }
    function email(value) {
      const e = required(value, 'Email').toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e)) {
        fail('Enter a valid email address.');
      }
      return e;
    }
    function metadataValues(payload) {
      const age = Number(payload.age);
      const qualities = payload.qualities || [];
      const guidelines = payload.guidelines || [];
      if (!data.metadata.ages.includes(age)) {
        fail('Choose an allowed age classification.');
      }
      if (
        !qualities.length ||
        qualities.some(function (q) {
          return !data.metadata.qualities.includes(q);
        })
      ) {
        fail('Choose at least one valid playback quality.');
      }
      if (
        guidelines.some(function (g) {
          return !data.metadata.guidelines.includes(g);
        })
      ) {
        fail('Choose valid viewing guidelines.');
      }
      return {
        age,
        qualities,
        guidelines
      };
    }
    // Each operation is a named data action used by app.js, not an HTTP endpoint.
    const operations = {
      async register(p) {
        const e = email(p.email);
        passwordCheck(String(p.password || ''));
        if (
          data.accounts.some(function (a) {
            return a.email === e;
          })
        ) {
          fail('An account already uses this email address.', 'CONFLICT');
        }
        const a = {
          id: id(),
          email: e,
          role: 'member',
          verified: false,
          trialEnds: now() + 7 * day
        };
        data.accounts.push(a);
        passwords.set(a.id, p.password);
        const token = id();
        inbox.push({
          kind: 'verify',
          email: e,
          token,
          accountId: a.id,
          used: false
        });
        return {
          email: e
        };
      },
      async verify(p) {
        const mail = inbox.find(function (m) {
          return m.kind === 'verify' && m.token === p.token && !m.used;
        });
        if (!mail) {
          fail(
            'This verification link is invalid or has already been used.',
            'INVALID_LINK'
          );
        }
        data.accounts.find(function (a) {
          return a.id === mail.accountId;
        }).verified = true;
        mail.used = true;
        return {
          verified: true
        };
      },
      async login(p) {
        const a = data.accounts.find(function (a) {
          return a.email === email(p.email);
        });
        if (a && (blockedUntil.get(a.id) || 0) > now()) {
          fail(
            'Your account is temporarily blocked after three incorrect passwords. Try again later.',
            'BLOCKED'
          );
        }
        if (!a || passwords.get(a.id) !== p.password) {
          if (a) {
            const attempts = (failedAttempts.get(a.id) || 0) + 1;
            failedAttempts.set(a.id, attempts);
            if (attempts >= 3) {
              blockedUntil.set(a.id, now() + 60000);
              failedAttempts.set(a.id, 0);
              fail(
                'Your account is temporarily blocked after three incorrect passwords. Try again later.',
                'BLOCKED'
              );
            }
          }
          fail('Email or password is incorrect.', 'CREDENTIALS');
        }
        if (!a.verified) {
          fail('Verify your email address before logging in.', 'UNVERIFIED');
        }
        failedAttempts.delete(a.id);
        session = {
          accountId: a.id,
          email: a.email,
          role: a.role
        };
        return session;
      },
      async recovery(p) {
        const e = email(p.email);
        const a = data.accounts.find(function (a) {
          return a.email === e;
        });
        if (a) {
          inbox.push({
            kind: 'reset-password',
            email: e,
            token: id(),
            accountId: a.id,
            used: false
          });
        }
        return {
          accepted: true
        };
      },
      async resetPassword(p) {
        const mail = inbox.find(function (m) {
          return m.kind === 'reset-password' && m.token === p.token && !m.used;
        });
        if (!mail) {
          fail('This reset link is invalid or has already been used.', 'INVALID_LINK');
        }
        passwordCheck(String(p.password || ''));
        passwords.set(mail.accountId, p.password);
        mail.used = true;
        failedAttempts.delete(mail.accountId);
        blockedUntil.delete(mail.accountId);
        session = null;
        return {
          saved: true
        };
      },
      async profiles() {
        const a = account();
        return data.profiles.filter(function (p) {
          return p.accountId === a.id;
        });
      },
      async profile(p) {
        return profile(p.id);
      },
      async saveProfile(p) {
        const a = account();
        const name = required(p.name, 'Profile name');
        const age = Number(p.age);
        if (!data.metadata.ages.includes(age)) {
          fail('Choose an allowed age category.');
        }
        if (name.length > 60) {
          fail('Profile names must be at most 60 characters.');
        }
        if (
          p.image &&
          (!/^data:image\/(png|jpeg|webp);base64,/.test(p.image) ||
            p.image.length > 1400000)
        ) {
          fail('Choose a PNG, JPEG or WebP image smaller than 1 MB.');
        }
        const current = p.id
          ? profile(p.id)
          : {
              id: id(),
              accountId: a.id,
              preferences: null
            };
        Object.assign(current, {
          name,
          age,
          image: p.image || ''
        });
        if (!p.id) {
          data.profiles.push(current);
        }
        return current;
      },
      async deleteProfile(p) {
        profile(p.id);
        data.profiles = data.profiles.filter(function (x) {
          return x.id !== p.id;
        });
        data.watchList = data.watchList.filter(function (x) {
          return x.profileId !== p.id;
        });
        data.viewings = data.viewings.filter(function (x) {
          return x.profileId !== p.id;
        });
        return {
          removed: true
        };
      },
      async options() {
        account();
        return data.metadata;
      },
      async preferences(p) {
        return preferences(profile(p.profileId));
      },
      async savePreferences(p) {
        const pro = profile(p.profileId);
        const minAge = Number(p.minAge);
        const maxAge = Number(p.maxAge);
        if (
          !data.metadata.ages.includes(minAge) ||
          !data.metadata.ages.includes(maxAge) ||
          minAge > maxAge
        ) {
          fail('Minimum age classification cannot exceed maximum age classification.');
        }
        if (p.type && !['film', 'series'].includes(p.type)) {
          fail('Choose films, series or both.');
        }
        if (
          (p.genres || []).some(function (g) {
            return !data.metadata.genres.includes(g);
          }) ||
          (p.excluded || []).some(function (g) {
            return !data.metadata.guidelines.includes(g);
          })
        ) {
          fail('Select valid preferences.');
        }
        pro.preferences = {
          genres: p.genres || [],
          type: p.type || '',
          minAge,
          maxAge,
          excluded: p.excluded || []
        };
        return pro.preferences;
      },
      async catalogue(p) {
        const pro = profile(p.profileId);
        let list = data.titles.filter(function (t) {
          return t.published && permitted(pro, t);
        });
        if (p.query) {
          list = list.filter(function (t) {
            return t.name.toLowerCase().includes(p.query.toLowerCase());
          });
        }
        if (p.genre) {
          list = list.filter(function (t) {
            return t.genres.includes(p.genre);
          });
        }
        if (p.type) {
          list = list.filter(function (t) {
            return t.type === p.type;
          });
        }
        const pageCount = Math.max(1, Math.ceil(list.length / 8));
        const page = Math.min(Math.max(1, Number(p.page) || 1), pageCount);
        return {
          items: list.slice((page - 1) * 8, page * 8),
          page,
          pageCount,
          total: list.length
        };
      },
      async title(p) {
        return userTitle(p.profileId, p.id);
      },
      async seasons(p) {
        if (account().role !== 'manager') {
          userTitle(p.profileId, p.seriesId);
        }
        return data.seasons
          .filter(function (s) {
            return s.seriesId === p.seriesId;
          })
          .sort(function (a, b) {
            return a.number - b.number;
          });
      },
      async episodes(p) {
        const season =
          data.seasons.find(function (s) {
            return s.id === p.seasonId;
          }) || fail('Season not found.', 'NOT_FOUND');
        const all = data.episodes
          .filter(function (e) {
            return e.seasonId === season.id;
          })
          .sort(function (a, b) {
            return a.number - b.number;
          });
        if (account().role === 'manager') {
          return all;
        }
        userTitle(p.profileId, season.seriesId);
        const pro = profile(p.profileId);
        const pref = preferences(pro);
        return all.filter(function (e) {
          return (
            e.age <= pro.age &&
            !e.guidelines.some(function (g) {
              return pref.excluded.includes(g);
            })
          );
        });
      },
      async watchList(p) {
        const pro = profile(p.profileId);
        return data.watchList
          .filter(function (w) {
            return w.profileId === pro.id;
          })
          .map(function (w) {
            return data.titles.find(function (t) {
              return t.id === w.titleId && t.published;
            });
          })
          .filter(function (t) {
            return t && permitted(pro, t);
          });
      },
      async saveWatchList(p) {
        userTitle(p.profileId, p.titleId);
        if (
          !data.watchList.some(function (w) {
            return w.profileId === p.profileId && w.titleId === p.titleId;
          })
        ) {
          data.watchList.push({
            profileId: p.profileId,
            titleId: p.titleId
          });
        }
        return {
          saved: true
        };
      },
      async removeWatchList(p) {
        profile(p.profileId);
        data.watchList = data.watchList.filter(function (w) {
          return !(w.profileId === p.profileId && w.titleId === p.titleId);
        });
        return {
          removed: true
        };
      },
      async playback(p) {
        const title = userTitle(p.profileId, p.titleId);
        const pro = profile(p.profileId);
        let playable = title;
        let next = null;
        if (title.type === 'series') {
          const episode =
            data.episodes.find(function (e) {
              return e.id === p.episodeId;
            }) || fail('Choose an episode before playing.', 'NOT_FOUND');
          const season = data.seasons.find(function (s) {
            return s.id === episode.seasonId;
          });
          if (
            !season ||
            season.seriesId !== title.id ||
            episode.age > pro.age ||
            episode.guidelines.some(function (g) {
              return preferences(pro).excluded.includes(g);
            })
          ) {
            fail('This episode is not available to this profile.', 'FORBIDDEN');
          }
          playable = episode;
          const seasons = data.seasons
            .filter(function (s) {
              return s.seriesId === title.id;
            })
            .sort(function (a, b) {
              return a.number - b.number;
            });
          const episodes = seasons.flatMap(function (s) {
            return data.episodes
              .filter(function (e) {
                return e.seasonId === s.id;
              })
              .sort(function (a, b) {
                return a.number - b.number;
              });
          });
          next =
            episodes[
              episodes.findIndex(function (e) {
                return e.id === episode.id;
              }) + 1
            ] || null;
        }
        const a = account();
        const sub = data.subscriptions.find(function (s) {
          return s.accountId === a.id;
        });
        if (!sub && !(a.trialEnds > now())) {
          fail(
            'An active trial or subscription is needed to play this title.',
            'PAYMENT_BLOCK'
          );
        }
        const plan = sub ? sub.plan : 'UHD';
        const planQualities = data.metadata.qualities.slice(
          0,
          data.metadata.qualities.indexOf(plan) + 1
        );
        const qualities = playable.qualities.filter(function (q) {
          return planQualities.includes(q);
        });
        if (!qualities.length) {
          fail('No playback quality is available for this plan and title.', 'FORBIDDEN');
        }
        const viewing = data.viewings
          .filter(function (v) {
            return (
              v.profileId === pro.id &&
              v.titleId === title.id &&
              (v.episodeId || '') === (p.episodeId || '')
            );
          })
          .at(-1);
        return {
          title,
          playable,
          next,
          qualities,
          viewing: viewing || null
        };
      },
      async startViewing(p) {
        const play = await operations.playback(p);
        if (!play.qualities.includes(p.quality)) {
          fail('That quality is not allowed by the subscription and title.', 'FORBIDDEN');
        }
        const record = {
          id: id(),
          profileId: p.profileId,
          titleId: p.titleId,
          episodeId: p.episodeId || '',
          quality: p.quality,
          startedAt: new Date().toISOString(),
          watchedDuration: 0,
          position: play.viewing ? play.viewing.position : 0,
          completed: false,
          autoplay: Boolean(p.autoplay)
        };
        data.viewings.push(record);
        return record;
      },
      async saveViewing(p) {
        // The real database will handle completion with its required trigger.
        const v =
          data.viewings.find(function (v) {
            return v.id === p.id;
          }) || fail('Viewing session not found.', 'NOT_FOUND');
        profile(v.profileId);
        const play = await operations.playback({
          profileId: v.profileId,
          titleId: v.titleId,
          episodeId: v.episodeId
        });
        const position = Number(p.position);
        const watchedDuration = Number(p.watchedDuration);
        if (
          !Number.isFinite(position) ||
          position < 0 ||
          position > play.playable.duration ||
          !Number.isFinite(watchedDuration) ||
          watchedDuration < 0
        ) {
          fail('Viewing progress is invalid.');
        }
        Object.assign(v, {
          position,
          watchedDuration,
          completed: position >= play.playable.duration,
          autoplay: Boolean(p.autoplay)
        });
        const allEpisodes = data.episodes.filter(function (e) {
          return data.seasons.some(function (s) {
            return s.id === e.seasonId && s.seriesId === v.titleId;
          });
        });
        const complete =
          play.title.type === 'film'
            ? v.completed
            : allEpisodes.length > 0 &&
              allEpisodes.every(function (e) {
                return data.viewings.some(function (x) {
                  return (
                    x.profileId === v.profileId && x.episodeId === e.id && x.completed
                  );
                });
              });
        if (complete) {
          data.watchList = data.watchList.filter(function (w) {
            return !(w.profileId === v.profileId && w.titleId === v.titleId);
          });
        }
        return v;
      },
      async subscription() {
        const a = account();
        return {
          current:
            data.subscriptions.find(function (s) {
              return s.accountId === a.id;
            }) || null,
          trialEnds: a.trialEnds || null,
          plans: Object.entries(samplePrices).map(function ([name, price]) {
            return {
              name,
              price
            };
          })
        };
      },
      async subscribe(p) {
        const a = account();
        if (!Object.hasOwn(samplePrices, p.plan)) {
          fail('Choose a valid subscription plan.');
        }
        let current = data.subscriptions.find(function (s) {
          return s.accountId === a.id;
        });
        if (current) {
          current.plan = p.plan;
        } else {
          current = {
            accountId: a.id,
            plan: p.plan
          };
          data.subscriptions.push(current);
        }
        // Demo offer only: the final referral eligibility, amount and term remain undecided.
        const invite = data.invitations.find(function (i) {
          return i.inviteeId === a.id && i.status === 'linked';
        });
        if (
          invite &&
          !data.benefits.some(function (b) {
            return b.accountId === a.id || b.accountId === invite.inviterId;
          })
        ) {
          const ends = now() + 30 * day;
          data.benefits.push(
            {
              accountId: a.id,
              amount: 1,
              ends
            },
            {
              accountId: invite.inviterId,
              amount: 1,
              ends
            }
          );
          invite.status = 'active';
          invite.ends = ends;
        }
        const benefit = data.benefits.find(function (b) {
          return b.accountId === a.id && b.ends > now();
        });
        data.payments.push({
          id: id(),
          accountId: a.id,
          date: new Date().toISOString(),
          amount: samplePrices[p.plan] - (benefit ? benefit.amount : 0),
          discount: benefit ? benefit.amount : 0,
          status: 'paid'
        });
        return current;
      },
      async payments() {
        const a = account();
        return data.payments
          .filter(function (p) {
            return p.accountId === a.id;
          })
          .sort(function (a, b) {
            return b.date.localeCompare(a.date);
          });
      },
      async invitations() {
        const a = account();
        return data.invitations
          .filter(function (i) {
            return i.inviterId === a.id || i.inviteeId === a.id;
          })
          .map(function (i) {
            return {
              ...i,
              benefit:
                data.benefits.find(function (b) {
                  return b.accountId === a.id && b.ends > now();
                }) || null
            };
          });
      },
      async createInvitation() {
        const a = account();
        const existing = data.invitations.find(function (i) {
          return i.inviterId === a.id && !i.inviteeId;
        });
        if (existing) {
          return existing;
        }
        const i = {
          id: id(),
          code: id().slice(0, 8).toUpperCase(),
          inviterId: a.id,
          inviteeId: null,
          status: 'available'
        };
        data.invitations.push(i);
        return i;
      },
      async linkInvitation(p) {
        const a = account();
        const i = data.invitations.find(function (i) {
          return i.code === p.code;
        });
        if (!i) {
          fail('This invitation code is not valid.', 'INVALID_INVITATION');
        }
        if (i.inviterId === a.id) {
          fail('You cannot accept your own invitation.');
        }
        if (i.inviteeId === a.id) {
          return {
            linked: true
          };
        }
        if (
          i.inviteeId ||
          data.invitations.some(function (i) {
            return i.inviteeId === a.id;
          })
        ) {
          fail('An invitation has already been accepted.', 'CONFLICT');
        }
        i.inviteeId = a.id;
        i.status = 'linked';
        return {
          linked: true
        };
      },
      async managerTitles() {
        manager();
        return data.titles.filter(function (t) {
          return t.published;
        });
      },
      async managerTitle(p) {
        manager();
        return findTitle(p.id);
      },
      async saveTitle(p) {
        manager();
        const name = required(p.name, 'Title');
        const values = metadataValues(p);
        const genres = p.genres || [];
        if (!['film', 'series'].includes(p.type)) {
          fail('Choose Film or Series.');
        }
        if (
          !genres.length ||
          genres.some(function (g) {
            return !data.metadata.genres.includes(g);
          })
        ) {
          fail('Choose at least one genre.');
        }
        const duration = Number(p.duration || 5400);
        if (!Number.isFinite(duration) || duration <= 0) {
          fail('Duration must be a positive number of seconds.');
        }
        const t = p.id
          ? findTitle(p.id)
          : {
              id: id(),
              published: true
            };
        if (p.id && t.type !== p.type) {
          fail(
            'Existing title type cannot be changed in this demo. Create a separate title.',
            'CONFLICT'
          );
        }
        Object.assign(t, {
          name,
          type: p.type,
          description: required(p.description, 'Description'),
          genres,
          duration,
          ...values
        });
        if (!p.id) {
          data.titles.push(t);
        }
        return t;
      },
      async removeTitle(p) {
        manager();
        findTitle(p.id).published = false;
        return {
          removed: true
        };
      },
      async season(p) {
        manager();
        return (
          data.seasons.find(function (s) {
            return s.id === p.id;
          }) || fail('Season not found.', 'NOT_FOUND')
        );
      },
      async saveSeason(p) {
        manager();
        const title = findTitle(p.seriesId);
        if (title.type !== 'series') {
          fail('Choose a series.');
        }
        const number = Number(p.number);
        if (!Number.isInteger(number) || number < 1) {
          fail('Season number must be a positive whole number.');
        }
        if (
          data.seasons.some(function (s) {
            return s.seriesId === p.seriesId && s.number === number && s.id !== p.id;
          })
        ) {
          fail('This series already has that season number.', 'CONFLICT');
        }
        const season = p.id
          ? data.seasons.find(function (s) {
              return s.id === p.id && s.seriesId === p.seriesId;
            })
          : {
              id: id(),
              seriesId: p.seriesId
            };
        if (!season) {
          fail('Season not found.', 'NOT_FOUND');
        }
        Object.assign(season, {
          number,
          name: String(p.name || '').trim()
        });
        if (!p.id) {
          data.seasons.push(season);
        }
        return season;
      },
      async removeSeason(p) {
        manager();
        const season = await operations.season(p);
        if (
          data.episodes.some(function (e) {
            return e.seasonId === season.id;
          })
        ) {
          fail('Remove the episodes before removing this season.', 'CONFLICT');
        }
        data.seasons = data.seasons.filter(function (s) {
          return s.id !== p.id;
        });
        return {
          removed: true
        };
      },
      async managerEpisode(p) {
        manager();
        return (
          data.episodes.find(function (e) {
            return e.id === p.id;
          }) || fail('Episode not found.', 'NOT_FOUND')
        );
      },
      async saveEpisode(p) {
        manager();
        if (
          !data.seasons.some(function (s) {
            return s.id === p.seasonId;
          })
        ) {
          fail('Choose a valid parent season.');
        }
        const number = Number(p.number);
        const duration = Number(p.duration);
        const values = metadataValues(p);
        if (
          !Number.isInteger(number) ||
          number < 1 ||
          !Number.isFinite(duration) ||
          duration <= 0
        ) {
          fail('Episode number and duration must be positive values.');
        }
        if (
          data.episodes.some(function (e) {
            return e.seasonId === p.seasonId && e.number === number && e.id !== p.id;
          })
        ) {
          fail('This season already has that episode number.', 'CONFLICT');
        }
        const e = p.id
          ? await operations.managerEpisode(p)
          : {
              id: id()
            };
        Object.assign(e, {
          seasonId: p.seasonId,
          number,
          name: required(p.name, 'Episode title'),
          description: required(p.description, 'Description'),
          duration,
          ...values
        });
        if (!p.id) {
          data.episodes.push(e);
        }
        return e;
      },
      async removeEpisode(p) {
        manager();
        await operations.managerEpisode(p);
        data.episodes = data.episodes.filter(function (e) {
          return e.id !== p.id;
        });
        return {
          removed: true
        };
      },
      async saveMetadata(p) {
        manager();
        if (!['genres', 'guidelines'].includes(p.group)) {
          fail('This metadata group uses fixed reference values.');
        }
        const name = required(p.name, 'Label');
        const list = data.metadata[p.group];
        if (
          list.some(function (x) {
            return x.toLowerCase() === name.toLowerCase() && x !== p.original;
          })
        ) {
          fail('This label already exists.', 'CONFLICT');
        }
        if (p.original) {
          const index = list.indexOf(p.original);
          if (index < 0) {
            fail('Value no longer exists.', 'NOT_FOUND');
          }
          list[index] = name;
          for (const t of [...data.titles, ...data.episodes])
            if (t[p.group]) {
              t[p.group] = t[p.group].map(function (v) {
                return v === p.original ? name : v;
              });
            }
          for (const pro of data.profiles)
            if (pro.preferences) {
              const key = p.group === 'genres' ? 'genres' : 'excluded';
              pro.preferences[key] = pro.preferences[key].map(function (v) {
                return v === p.original ? name : v;
              });
            }
        } else {
          list.push(name);
        }
        return {
          saved: true
        };
      },
      async removeMetadata(p) {
        manager();
        if (!['genres', 'guidelines'].includes(p.group)) {
          fail('This group is fixed.');
        }
        if (
          [...data.titles, ...data.episodes].some(function (t) {
            return t[p.group] && t[p.group].includes(p.name);
          }) ||
          data.profiles.some(function (pro) {
            if (!pro.preferences) {
              return false;
            }
            const key = p.group === 'genres' ? 'genres' : 'excluded';
            return pro.preferences[key].includes(p.name);
          })
        ) {
          fail('This value is referenced and cannot be removed.', 'CONFLICT');
        }
        data.metadata[p.group] = data.metadata[p.group].filter(function (v) {
          return v !== p.name;
        });
        return {
          removed: true
        };
      }
    };
    return {
      async request(operation, payload = {}) {
        // Waiting here imitates a request. clone() prevents a screen from changing
        // the stored records without going through a save operation.
        if (latency) {
          await new Promise(function (resolve) {
            return setTimeout(resolve, latency);
          });
        }
        if (failNext) {
          failNext = false;
          fail(
            'We could not complete this request. Your changes were not applied. Try again.',
            'NETWORK'
          );
        }
        if (!Object.hasOwn(operations, operation)) {
          fail('This demo operation is unavailable.', 'NOT_FOUND');
        }
        return clone(await operations[operation](payload));
      },
      session: function () {
        return clone(session);
      },
      signOut: function () {
        session = null;
      },
      mailbox: function () {
        return clone(
          inbox
            .filter(function (m) {
              return !m.used;
            })
            .map(function ({ kind, email, token }) {
              return {
                kind,
                email,
                token
              };
            })
        );
      },
      simulate(type) {
        if (type === 'network') {
          failNext = true;
        }
        if (type === 'password-service') {
          passwordServiceDown = !passwordServiceDown;
          return passwordServiceDown;
        }
      },
      reset
    };
  }
  const exports = {
    createClient,
    DemoError
  };
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = exports;
  } else {
    root.StreamFlixDemo = exports;
  }
})(globalThis);
