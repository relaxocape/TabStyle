// Runs the service on this computer together with a stand-in for Mojang, for the online part of the game tests:
//
//   node test/local.js
//   JAVA_TOOL_OPTIONS="-Dtabstyle.service=http://localhost:8787 -Dminecraft.api.session.host=http://localhost:8787/mojang
//     -Dminecraft.api.services.host=http://localhost:8787/mojang -Dminecraft.api.profiles.host=http://localhost:8787/mojang"
//     ./gradlew -p v1_21 runClientGameTest
//
// The tests can also look into the database (GET /test/look?id=), put a design there (POST) and cut the connection
// (POST /test/down?on=1).

import { createServer } from 'node:http'
import { createTestHarness } from 'wrangler'
import { cleanStyle } from '../src/style.js'
import { certificates, publicKeys } from './mojang.js'

const PORT = Number(process.env.PORT ?? 8787)
let player = ''
let down = false

const service = createTestHarness({
  workers: [
    {
      configPath: new URL('../wrangler.jsonc', import.meta.url),
      vars: { KEYS: publicKeys },
      secrets: { SECRET: 'x'.repeat(64) },
    },
  ],
})
await service.listen()
await service.getWorker().applyD1Migrations('DB')
const { DB } = await service.getWorker().getEnv()

async function answer(request, body) {
  const url = new URL(request.url, 'http://localhost')
  const query = url.searchParams
  switch (`${request.method} ${url.pathname}`) {
    case 'POST /mojang/player/certificates':
      console.log('certificates for', request.headers['user-agent'])
      if (!request.headers['content-type']?.startsWith('application/json')) {
        return [415] // like Mojang, which takes no web forms
      }
      return [200, JSON.stringify({ ...certificates(player), test: undefined })]
    case 'POST /test/player': // whose login the game has
      player = query.get('id')
      return [200, '{}']
    case 'GET /test/look': {
      const row = await DB.prepare('SELECT style FROM looks WHERE id = ?1').bind(query.get('id')).first()
      return [200, row?.style ?? '{}']
    }
    case 'POST /test/look':
      await DB.prepare('INSERT OR REPLACE INTO looks (id, style, updated) VALUES (?1, ?2, 0)')
        .bind(query.get('id'), JSON.stringify(cleanStyle(JSON.parse(body))))
        .run()
      return [200, '{}']
    case 'POST /test/down':
      down = query.get('on') === '1'
      return [200, '{}']
  }
  if (url.pathname.startsWith('/mojang/')) {
    return [404]
  }
  if (down) {
    return null
  }
  const { method, headers } = request
  const response = await service.fetch(url.pathname, {
    method,
    headers: headers.authorization ? { Authorization: headers.authorization } : {},
    body: body || undefined,
  })
  console.log(method, url.pathname, response.status)
  return [response.status, await response.text()]
}

createServer(async (request, response) => {
  let body = ''
  for await (const part of request) {
    body += part
  }
  const result = await answer(request, body).catch((e) => [500, String(e)])
  if (!result) {
    return request.socket.destroy()
  }
  response.writeHead(result[0], { 'Content-Type': 'application/json' }).end(result[1])
}).listen(PORT, () => console.log('ready'))
