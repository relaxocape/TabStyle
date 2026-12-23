// A stand-in for what sign-ins need from Mojang: its public keys, and the certified key pair of an account.

import { createSign, generateKeyPairSync } from 'node:crypto'

const newKeys = (bits) => generateKeyPairSync('rsa', { modulusLength: bits })
const der = (key) => key.export({ type: 'spki', format: 'der' })
const pem = (kind, bytes) => `-----BEGIN RSA ${kind} KEY-----\n${bytes.toString('base64').replace(/.{76}/g, '$&\n')}\n-----END RSA ${kind} KEY-----\n`
const mojang = newKeys(4096)

export const sign = (hash, key, ...parts) => {
  const signer = createSign(hash)
  parts.forEach((part) => signer.update(part))
  return signer.sign(key).toString('base64')
}

export const publicKeys = [newKeys(2048), mojang].map((k) => der(k.publicKey).toString('base64'))

/** The answer of POST /player/certificates. */
export function certificates(id, seconds = 48 * 60 * 60) {
  const keys = newKeys(2048)
  const expires = Date.now() + seconds * 1000
  const head = Buffer.alloc(24)
  head.write(id.replaceAll('-', ''), 'hex')
  head.writeBigInt64BE(BigInt(expires), 16)
  return {
    keyPair: {
      privateKey: pem('PRIVATE', keys.privateKey.export({ type: 'pkcs8', format: 'der' })),
      publicKey: pem('PUBLIC', der(keys.publicKey)),
    },
    publicKeySignature: 'old',
    publicKeySignatureV2: sign('RSA-SHA1', mojang.privateKey, head, der(keys.publicKey)),
    expiresAt: new Date(expires).toISOString().replace('Z', '123456Z'), // Mojang writes more digits than JavaScript
    refreshedAfter: new Date(expires - 8 * 60 * 60 * 1000).toISOString(),
    test: { keys, expires, key: der(keys.publicKey).toString('base64') },
  }
}
