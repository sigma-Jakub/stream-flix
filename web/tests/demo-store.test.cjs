const test = require('node:test');
const assert = require('node:assert/strict');
const { createClient } = require('../public/demo-store.js');
const fresh = () => createClient({ latency: 0 });
const login = (c, email = 'viewer@example.test') => c.request('login', { email, password: 'Demo123!' });
async function newAccount(c, email = 'new@example.test') {
  await c.request('register', { email, password: 'Example123!' });
  await c.request('verify', { token: c.mailbox().find(m => m.email === email && m.kind === 'verify').token });
  await c.request('login', { email, password: 'Example123!' });
}
const rejectsCode = (promise, code) => assert.rejects(promise, error => error.code === code);

test('registration requires verification and links cannot be reused', async () => {
  const c = fresh();
  await c.request('register', { email: 'new@example.test', password: 'Example123!' });
  await rejectsCode(c.request('login', { email: 'new@example.test', password: 'Example123!' }), 'UNVERIFIED');
  const token = c.mailbox()[0].token;
  await c.request('verify', { token });
  await rejectsCode(c.request('verify', { token }), 'INVALID_LINK');
  const session = await c.request('login', { email: 'new@example.test', password: 'Example123!' });
  assert.equal(session.role, 'member'); assert.equal(session.password, undefined);
});

test('three failed logins block; password recovery restores access with the new password', async () => {
  const c = fresh();
  for (let i=0;i<2;i++) await rejectsCode(c.request('login',{email:'viewer@example.test',password:'wrong'}),'CREDENTIALS');
  await rejectsCode(c.request('login',{email:'viewer@example.test',password:'wrong'}),'BLOCKED');
  await rejectsCode(login(c),'BLOCKED');
  await c.request('recovery',{email:'viewer@example.test'});
  const token = c.mailbox()[0].token;
  await c.request('resetPassword',{token,password:'Changed123!'});
  await rejectsCode(c.request('resetPassword',{token,password:'Changed123!'}),'INVALID_LINK');
  await rejectsCode(login(c),'CREDENTIALS');
  assert.equal((await c.request('login',{email:'viewer@example.test',password:'Changed123!'})).email,'viewer@example.test');
});

test('leaked-password and unavailable-service states do not create an account', async () => {
  const c=fresh();
  await rejectsCode(c.request('register',{email:'new@example.test',password:'password123'}),'LEAKED_PASSWORD');
  c.simulate('password-service');
  await rejectsCode(c.request('register',{email:'new@example.test',password:'Example123!'}),'SERVICE');
  assert.equal(c.mailbox().length,0);
});

test('ownership checks reject direct access to other household profiles and progress', async () => {
  const c=fresh(); await login(c);
  for (const [operation,payload] of [['profile',{id:'other'}],['saveProfile',{id:'other',name:'Changed',age:18}],['deleteProfile',{id:'other'}],['preferences',{profileId:'other'}],['watchList',{profileId:'other'}],['playback',{profileId:'other',titleId:'t1'}]]) {
    await rejectsCode(c.request(operation,payload),'FORBIDDEN');
  }
});

test('preferences cannot bypass profile age restrictions or reveal restricted details', async () => {
  const c=fresh(); await login(c);
  await c.request('savePreferences',{profileId:'child',genres:[],type:'',minAge:0,maxAge:18,excluded:[]});
  const result=await c.request('catalogue',{profileId:'child'});
  assert.ok(result.items.every(t=>t.age<=9));
  await rejectsCode(c.request('title',{profileId:'child',id:'t9'}),'FORBIDDEN');
  await assert.rejects(c.request('savePreferences',{profileId:'child',minAge:18,maxAge:0}));
});

test('personal watch-list writes are idempotent and completion affects only that profile', async () => {
  const c=fresh(); await login(c);
  await c.request('saveWatchList',{profileId:'adult',titleId:'t1'});
  await c.request('saveWatchList',{profileId:'child',titleId:'t1'});
  assert.equal((await c.request('watchList',{profileId:'adult'})).filter(t=>t.id==='t1').length,1);
  const v=await c.request('startViewing',{profileId:'adult',titleId:'t1',quality:'HD'});
  await c.request('saveViewing',{id:v.id,position:5400,watchedDuration:5400});
  assert.ok(!(await c.request('watchList',{profileId:'adult'})).some(t=>t.id==='t1'));
  assert.ok((await c.request('watchList',{profileId:'child'})).some(t=>t.id==='t1'));
});

test('plan and title quality intersection is enforced on direct session creation', async () => {
  const c=fresh(); await login(c);
  await rejectsCode(c.request('startViewing',{profileId:'adult',titleId:'t1',quality:'UHD'}),'FORBIDDEN');
  await c.request('subscribe',{plan:'SD'});
  const play=await c.request('playback',{profileId:'adult',titleId:'t3'});
  assert.deepEqual(play.qualities,['SD']);
  await rejectsCode(c.request('startViewing',{profileId:'adult',titleId:'t3',quality:'HD'}),'FORBIDDEN');
});

test('saved viewing position resumes independently for each profile', async () => {
  const c=fresh(); await login(c);
  const v=await c.request('startViewing',{profileId:'adult',titleId:'t1',quality:'HD'});
  await c.request('saveViewing',{id:v.id,position:125,watchedDuration:45});
  assert.equal((await c.request('playback',{profileId:'adult',titleId:'t1'})).viewing.position,125);
  assert.equal((await c.request('playback',{profileId:'child',titleId:'t1'})).viewing,null);
});

test('series completion in the demo requires all episodes rather than a single episode', async () => {
  const c=fresh(); await login(c);
  await c.request('saveWatchList',{profileId:'adult',titleId:'t2'});
  const seasons=await c.request('seasons',{profileId:'adult',seriesId:'t2'});
  const all=[];
  for(const s of seasons) all.push(...await c.request('episodes',{profileId:'adult',seasonId:s.id}));
  for(let i=0;i<all.length;i++) {
    const e=all[i],v=await c.request('startViewing',{profileId:'adult',titleId:'t2',episodeId:e.id,quality:'HD',autoplay:i>0});
    await c.request('saveViewing',{id:v.id,position:e.duration,watchedDuration:e.duration,autoplay:i>0});
    const present=(await c.request('watchList',{profileId:'adult'})).some(t=>t.id==='t2');
    assert.equal(present,i<all.length-1);
  }
});

test('member cannot mutate catalogue; manager season conflicts preserve existing records', async () => {
  const c=fresh(); await login(c);
  await rejectsCode(c.request('removeTitle',{id:'t1'}),'FORBIDDEN');
  c.signOut(); await login(c,'manager@example.test');
  await rejectsCode(c.request('saveSeason',{seriesId:'t2',number:1}),'CONFLICT');
  await rejectsCode(c.request('removeSeason',{id:'s2-1'}),'CONFLICT');
  assert.equal((await c.request('season',{id:'s2-1'})).number,1);
  const created=await c.request('saveSeason',{seriesId:'t2',number:3,name:'Final season'});
  await c.request('removeSeason',{id:created.id});
  await rejectsCode(c.request('season',{id:created.id}),'NOT_FOUND');
});

test('metadata renames update references and referenced values cannot be removed', async () => {
  const c=fresh(); await login(c,'manager@example.test');
  await rejectsCode(c.request('removeMetadata',{group:'genres',name:'Drama'}),'CONFLICT');
  await c.request('saveMetadata',{group:'genres',original:'Drama',name:'New Drama'});
  assert.ok((await c.request('managerTitle',{id:'t1'})).genres.includes('New Drama'));
  await c.request('saveMetadata',{group:'genres',name:'Unused'});
  await c.request('removeMetadata',{group:'genres',name:'Unused'});
  assert.ok(!(await c.request('options')).genres.includes('Unused'));
});

test('invitation linking is replayable in the demo but discount starts only on paid selection', async () => {
  const c=fresh(); await newAccount(c);
  await c.request('linkInvitation',{code:'FRIEND'});
  await c.request('linkInvitation',{code:'FRIEND'});
  let invite=(await c.request('invitations'))[0]; assert.equal(invite.status,'linked'); assert.equal(invite.benefit,null);
  await c.request('subscribe',{plan:'HD'});
  invite=(await c.request('invitations'))[0]; assert.equal(invite.status,'active'); assert.equal(invite.benefit.amount,1);
  c.signOut(); await login(c,'friend@example.test');
  assert.equal((await c.request('invitations'))[0].benefit.amount,1);
});

test('failed mutation leaves data unchanged and returned records cannot modify the store', async () => {
  const c=fresh(); await login(c);
  const p=await c.request('profile',{id:'adult'});p.name='Injected';
  assert.equal((await c.request('profile',{id:'adult'})).name,'Main profile');
  c.simulate('network');
  await rejectsCode(c.request('deleteProfile',{id:'adult'}),'NETWORK');
  assert.equal((await c.request('profile',{id:'adult'})).name,'Main profile');
});
