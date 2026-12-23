import assert from 'node:assert/strict'
import { createPublicKey } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { after, before, test } from 'node:test'
import { createTestHarness } from 'wrangler'
import { MOJANG_KEYS } from '../src/mojang-keys.js'
import { cleanStyle } from '../src/style.js'
import { certificates, publicKeys, sign } from './mojang.js'

const file = (path) => new URL(path, import.meta.url)
const STEVE = '8667ba71-b85a-4004-af54-457a9734eed7'
const OTHER = '11111111-2222-4333-8444-555555555555'

let service

before(async () => {
  service = createTestHarness({
    workers: [
      {
        configPath: file('../wrangler.jsonc'),
        vars: { KEYS: publicKeys },
        secrets: { SECRET: 'x'.repeat(64) },
      },
    ],
  })
  await service.listen()
  await service.getWorker().applyD1Migrations('DB')
})

after(async () => {
  await service.close()
})

async function call(method, path, body, token) {
  const response = await service.fetch(path, {
    method,
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: body === undefined ? undefined : typeof body === 'string' ? body : JSON.stringify(body),
  })
  return { status: response.status, body: await response.json() }
}

async function claim(id, seconds) {
  const { nonce } = (await call('POST', '/v1/challenge', {})).body
  const { test, publicKeySignatureV2 } = certificates(id, seconds)
  const signature = sign('RSA-SHA256', test.keys.privateKey, `tabstyle:${nonce}`)
  return { id, expires: test.expires, key: test.key, certificate: publicKeySignatureV2, nonce, signature }
}

const signIn = async (id) => call('POST', '/v1/session', await claim(id))

test('a design can be saved, found and deleted', async () => {
  const session = await signIn(STEVE)
  assert.equal(session.status, 200)
  const { token } = session.body
  const style = { paint: 'GRADIENT', colors: [1, 2, 3], prefix: { text: '★' } }
  assert.equal((await call('PUT', '/v1/looks/me', { style }, token)).status, 200)
  // The last one is an entry a server made up, which must not spoil the answer.
  const found = await call('POST', '/v1/looks/find', { ids: [STEVE, OTHER, '00000000-0000-4000-0000-000000000001'] })
  assert.deepEqual(Object.keys(found.body.looks), [STEVE])
  assert.deepEqual(found.body.looks[STEVE].colors, [1, 2, 3])
  assert.equal(found.body.looks[STEVE].prefix.text, '★')
  assert.equal((await call('DELETE', '/v1/looks/me', undefined, token)).status, 200)
  assert.deepEqual((await call('POST', '/v1/looks/find', { ids: [STEVE] })).body.looks, {})
})

test('names and words are kept as they are, broken values are not', async () => {
  const { token } = (await signIn(STEVE)).body
  const style = {
    nickname: 'Käpt’n 🐱 §c\n!', obfuscated: true, extra: 'x', prefix: { text: '[ADMIN] ★★★★★', color: -5, bracket: 'NOPE' },
    suffix: 'text', colors: ['red'], animSpeed: 9999, rainbowSpread: null, motion: { a: 1 },
  }
  await call('PUT', '/v1/looks/me', { style }, token)
  const saved = (await call('POST', '/v1/looks/find', { ids: [STEVE] })).body.looks[STEVE]
  assert.equal(saved.nickname, 'Käpt’n 🐱 c!')
  assert.equal(saved.obfuscated, true)
  assert.ok(!('extra' in saved))
  assert.deepEqual(saved.prefix, { text: '[ADMIN] ★★★★★', bracket: 'NONE', matchName: true, color: 0xffd24a, bold: false, space: true })
  assert.equal(saved.suffix.text, '')
  assert.deepEqual(saved.colors, [0xffffff, 0x7fd1ff])
  assert.equal(saved.animSpeed, 3)
  assert.equal(saved.rainbowSpread, 1)
  assert.equal(saved.motion, 'NONE')
  await call('PUT', '/v1/looks/me', { style: { nickname: 'x'.repeat(500) } }, token)
  assert.equal((await call('POST', '/v1/looks/find', { ids: [STEVE] })).body.looks[STEVE].nickname.length, 32)
})

test('nobody can sign in as someone else', async () => {
  const good = await claim(STEVE)
  const other = await claim(OTHER)
  const enter = async (change) => (await call('POST', '/v1/session', { ...good, ...change })).status
  assert.equal(await enter({}), 200)
  assert.equal(await enter({ id: OTHER }), 403, 'a certificate counts for its own account only')
  assert.equal(await enter({ expires: good.expires + 1000 }), 403, 'the end cannot be moved')
  assert.equal(await enter({ key: other.key }), 403, 'the key has to be the certified one')
  assert.equal(await enter({ key: other.key, certificate: other.certificate, signature: other.signature }), 403)
  assert.equal(await enter({ signature: other.signature }), 403, 'only the owner can sign')
  assert.equal(await enter({ nonce: other.nonce }), 403, 'an old signature does not fit a new nonce')
  assert.equal(await enter({ certificate: '%%%' }), 403)
  assert.equal(await enter({ key: 'AAAA' }), 403)
  assert.equal(await enter({ id: STEVE.replaceAll('-', '') }), 400)
  assert.equal(await enter({ expires: 'soon' }), 400)
  assert.equal((await call('POST', '/v1/session', await claim(STEVE, -5))).status, 403, 'certificates end')
  const [value, expiry, signature] = good.nonce.split('.')
  for (const bad of ['', 'a.b.c', `${value}.${Number(expiry) + 999}.${signature}`, `${value}.1.${signature}`]) {
    assert.equal(await enter({ nonce: bad }), 400)
  }
  assert.equal((await call('PUT', '/v1/looks/me', { style: {} }, good.nonce)).status, 401, 'a nonce is not a token')
  assert.equal((await call('PUT', '/v1/looks/me', { style: {} })).status, 401)
  assert.equal((await call('DELETE', '/v1/looks/me')).status, 401)
})

test('the status shows that everything answers', async () => {
  assert.deepEqual(await call('GET', '/v1/status'), { status: 200, body: { ok: true } })
})

test('bad requests get a clear answer', async () => {
  assert.deepEqual((await call('POST', '/v1/looks/find', { ids: ["x' OR 1=1"] })).body, { looks: {} })
  assert.equal((await call('POST', '/v1/looks/find', { ids: Array(101).fill(STEVE) })).status, 400)
  assert.equal((await call('POST', '/v1/looks/find', { ids: [] })).status, 200)
  assert.equal((await call('POST', '/v1/looks/find', { ids: Array(100).fill(STEVE) })).status, 200)
  assert.equal((await call('POST', '/v1/looks/find', '[1]')).status, 400)
  assert.equal((await call('POST', '/v1/looks/find', '{')).status, 400)
  assert.equal((await call('POST', '/v1/looks/find', `"${'x'.repeat(20000)}"`)).status, 413)
  assert.equal((await call('GET', '/nope')).status, 404)
})

test('saving too often is slowed down', async () => {
  const { token } = (await signIn(OTHER)).body
  const answers = []
  for (let i = 0; i < 14; i++) {
    answers.push((await call('PUT', '/v1/looks/me', { style: {} }, token)).status)
  }
  assert.ok(answers.includes(429), answers.join(' '))
})

test('the keys of Mojang are readable', () => {
  assert.equal(MOJANG_KEYS.length, 2)
  for (const key of MOJANG_KEYS) {
    const { modulusLength } = createPublicKey({ key: Buffer.from(key, 'base64'), type: 'spki', format: 'der' }).asymmetricKeyDetails
    assert.equal(modulusLength, 4096)
  }
})

test('the service knows every setting of the mod', () => {
  const java = readFileSync(file('../../common/src/main/java/dev/tabstyle/core/NameStyle.java'), 'utf8')
  const fields = (text) => [...text.matchAll(/^\s+public [\w<>]+ (\w+)( = [^;]+)?;$/gm)].map((m) => m[1]).sort()
  const [affix, rest] = [java.split('class Affix {')[1].split('void sanitize')[0], java.split('// Name\n')[1].split('public NameStyle copy')[0]]
  assert.deepEqual(Object.keys(cleanStyle({}).prefix).sort(), fields(affix))
  assert.deepEqual(Object.keys(cleanStyle({})).sort(), fields(rest))
  // Every choice, such as the shapes of the background, has to be accepted too.
  const source = readFileSync(file('../src/style.js'), 'utf8')
  for (const [, name, body] of java.matchAll(/public enum (\w+) \{([^;}]*)/g)) {
    for (const [choice] of body.replaceAll(/\([^)]*\)/g, '').matchAll(/[A-Z_]{2,}/g)) {
      assert.ok(source.includes(`'${choice}'`), `${name}.${choice}`)
    }
  }
})
