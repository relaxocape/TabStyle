// The online part of TabStyle: keeps one design per Minecraft account and hands designs to players who ask.
//
//   POST   /v1/challenge            -> { nonce }
//   POST   /v1/session  {id,expires,key,certificate,nonce,signature} -> { token, seconds }
//   PUT    /v1/looks/me {style}      -> { ok }               needs the token
//   DELETE /v1/looks/me              -> { ok }               needs the token
//   POST   /v1/looks/find {ids}      -> { looks: { id: style } }
//   GET    /v1/status                -> { ok }
//
// Released versions of TabStyle keep asking the same way for years. So nothing here may change its meaning or go away:
// something new gets a new path.
//
// Mojang gives every account a key pair for signed chat, and certifies that the public key belongs to the account. The
// player's game signs the nonce with it, so the account is proven without this service ever seeing the login. Mojang
// itself does not have to be asked about the player, which it does not allow from Cloudflare.

import { MOJANG_KEYS } from './mojang-keys.js'
import { cleanStyle } from './style.js'

const NONCE_SECONDS = 120
const TOKEN_SECONDS = 12 * 60 * 60
const MAX_BODY = 16 * 1024
const MAX_IDS = 100
const ACCOUNT = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/
/** Real accounts have random ids (version 4), so nobody has to be looked up under another one. */
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/

class Problem extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

const json = (body, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' },
  })

const hex = (bytes) => [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, '0')).join('')
const now = () => Math.floor(Date.now() / 1000)

async function key(env) {
  if (!env.SECRET || env.SECRET.length < 32) {
    throw new Error('SECRET is missing or too short')
  }
  return crypto.subtle.importKey('raw', new TextEncoder().encode(env.SECRET), { name: 'HMAC', hash: 'SHA-256' }, false, [
    'sign',
    'verify',
  ])
}

/** Signs "kind.value.expiry". The kind keeps a nonce from ever passing as a token. */
async function seal(env, kind, value, seconds) {
  const text = `${value}.${now() + seconds}`
  return `${text}.${hex(await crypto.subtle.sign('HMAC', await key(env), new TextEncoder().encode(`${kind}.${text}`)))}`
}

async function unseal(env, kind, sealed) {
  const parts = typeof sealed === 'string' && sealed.length < 300 ? sealed.split('.') : []
  if (parts.length !== 3 || !/^[0-9a-f]{64}$/.test(parts[2]) || !(Number(parts[1]) > now())) {
    return null
  }
  const signature = Uint8Array.from(parts[2].match(/../g), (h) => parseInt(h, 16))
  const text = new TextEncoder().encode(`${kind}.${parts[0]}.${parts[1]}`)
  return (await crypto.subtle.verify('HMAC', await key(env), signature, text)) ? parts[0] : null
}

async function readBody(request) {
  const text = await request.text()
  if (text.length > MAX_BODY) {
    throw new Problem(413, 'Too long')
  }
  try {
    const body = JSON.parse(text)
    if (body !== null && typeof body === 'object' && !Array.isArray(body)) {
      return body
    }
  } catch {
    // Falls through to the same answer.
  }
  throw new Problem(400, 'Not a JSON object')
}

async function limit(limiter, who) {
  if (limiter && !(await limiter.limit({ key: who })).success) {
    throw new Problem(429, 'Too many requests')
  }
}

async function account(request, env) {
  const header = request.headers.get('Authorization') ?? ''
  const id = header.startsWith('Bearer ') ? await unseal(env, 'token', header.slice(7)) : null
  if (!id) {
    throw new Problem(401, 'Sign in first')
  }
  return id
}

/** For tests, env.KEYS can bring other keys than Mojang's. */
const certificateKeys = (env) =>
  Promise.all((env.KEYS ?? MOJANG_KEYS).map((k) => publicKey(fromBase64(k), 'SHA-1')))

const fromBase64 = (text) => Uint8Array.from(atob(text), (c) => c.charCodeAt(0))
const RSA = 'RSASSA-PKCS1-v1_5'
const publicKey = (der, hash) => crypto.subtle.importKey('spki', der, { name: RSA, hash }, false, ['verify'])

/** What Mojang signs: the account's id, the time when the certificate ends in milliseconds, and the public key. */
function certified(id, expires, key) {
  const bytes = new Uint8Array(24 + key.length)
  bytes.set(id.replaceAll('-', '').match(/../g).map((h) => parseInt(h, 16)))
  new DataView(bytes.buffer).setBigInt64(16, BigInt(expires))
  bytes.set(key, 24)
  return bytes
}

async function isOwner({ id, expires, key, certificate, nonce, signature }, mojang) {
  try {
    const der = fromBase64(key)
    const signed = certified(id, expires, der)
    const seal = fromBase64(certificate)
    const checks = await Promise.all(mojang.map((k) => crypto.subtle.verify(RSA, k, seal, signed)))
    const message = new TextEncoder().encode(`tabstyle:${nonce}`)
    return checks.includes(true) && (await crypto.subtle.verify(RSA, await publicKey(der, 'SHA-256'), fromBase64(signature), message))
  } catch {
    return false // not base64, or not a key
  }
}

/** For a look in the browser: whether everything this service needs is there. */
async function status(env) {
  const database = await env.DB.prepare('SELECT 1 FROM looks LIMIT 1').all()
  return json({ ok: database.success && (await certificateKeys(env)).length > 0 && (await key(env)) !== null })
}

async function openSession(request, env) {
  const claim = await readBody(request)
  const { id, expires, key, certificate, nonce, signature } = claim
  if (typeof id !== 'string' || !ACCOUNT.test(id) || !Number.isSafeInteger(expires)
    || [key, certificate, signature].some((v) => typeof v !== 'string') || !(await unseal(env, 'nonce', nonce))) {
    throw new Problem(400, 'Bad sign-in')
  }
  if (expires < Date.now() || !(await isOwner(claim, await certificateKeys(env)))) {
    throw new Problem(403, 'This account is not confirmed')
  }
  return json({ token: await seal(env, 'token', id, TOKEN_SECONDS), seconds: TOKEN_SECONDS })
}

async function saveLook(request, env) {
  const id = await account(request, env)
  await limit(env.WRITES, id)
  const { style } = await readBody(request)
  if (style === null || typeof style !== 'object') {
    throw new Problem(400, 'No style')
  }
  await env.DB.prepare(
    'INSERT INTO looks (id, style, updated) VALUES (?1, ?2, ?3) ON CONFLICT (id) DO UPDATE SET style = ?2, updated = ?3',
  )
    .bind(id, JSON.stringify(cleanStyle(style)), now())
    .run()
  return json({ ok: true })
}

async function deleteLook(request, env) {
  await env.DB.prepare('DELETE FROM looks WHERE id = ?1').bind(await account(request, env)).run()
  return json({ ok: true })
}

async function findLooks(request, env) {
  const asked = (await readBody(request)).ids
  if (!Array.isArray(asked) || asked.length > MAX_IDS) {
    throw new Problem(400, 'Bad ids')
  }
  // Servers put made-up entries into the tab list. One of them must not cost the others their look.
  const ids = asked.filter((id) => typeof id === 'string' && UUID.test(id))
  const looks = {}
  if (ids.length > 0) {
    const marks = ids.map((_, i) => `?${i + 1}`).join(',')
    const { results } = await env.DB.prepare(`SELECT id, style FROM looks WHERE id IN (${marks})`).bind(...ids).all()
    for (const row of results) {
      looks[row.id] = JSON.parse(row.style)
    }
  }
  return json({ looks })
}

export default {
  async fetch(request, env) {
    const route = `${request.method} ${new URL(request.url).pathname}`
    try {
      if (route === 'GET /') {
        return new Response('TabStyle online service. https://github.com/relaxocape/TabStyle\n')
      }
      await limit(env.REQUESTS, request.headers.get('CF-Connecting-IP') ?? 'local')
      switch (route) {
        case 'GET /v1/status':
          return await status(env)
        case 'POST /v1/challenge':
          return json({ nonce: await seal(env, 'nonce', crypto.randomUUID(), NONCE_SECONDS) })
        case 'POST /v1/session':
          return await openSession(request, env)
        case 'PUT /v1/looks/me':
          return await saveLook(request, env)
        case 'DELETE /v1/looks/me':
          return await deleteLook(request, env)
        case 'POST /v1/looks/find':
          return await findLooks(request, env)
        default:
          return json({ error: 'Not found' }, 404)
      }
    } catch (e) {
      if (e instanceof Problem) {
        return json({ error: e.message }, e.status)
      }
      console.error(e)
      return json({ error: 'Something went wrong' }, 500)
    }
  },
}
