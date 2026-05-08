const { spawn } = require('child_process')
const { createReadStream, existsSync } = require('fs')
const http = require('http')
const path = require('path')

if (process.env.ELECTRON_RUN_AS_NODE === '1' && !process.env.CAMPUS_TRADE_ELECTRON_RELAUNCHED) {
  const nextEnv = { ...process.env, CAMPUS_TRADE_ELECTRON_RELAUNCHED: '1' }
  delete nextEnv.ELECTRON_RUN_AS_NODE

  const executableName = path.basename(process.execPath).toLowerCase()
  const relaunchArgs = executableName === 'electron.exe' ? process.argv.slice(1) : []

  const child = spawn(process.execPath, relaunchArgs, {
    detached: true,
    stdio: 'ignore',
    env: nextEnv,
  })

  child.unref()
  process.exit(0)
}

const { app, BrowserWindow, ipcMain, Notification, shell } = require('electron')

const isDev = process.argv.includes('--dev')
const DEV_SERVER_URL = 'http://127.0.0.1:5173/#/ops-workbench'
const DESKTOP_HOST = '127.0.0.1'
const DESKTOP_PORT = 5174
const DESKTOP_BASE_URL = `http://${DESKTOP_HOST}:${DESKTOP_PORT}`
const DESKTOP_URL = `${DESKTOP_BASE_URL}/#/ops-workbench`
const DESKTOP_API_TARGETS = [
  { hostname: '127.0.0.1', port: 18081 },
  { hostname: '127.0.0.1', port: 18082 },
]
const RENDERER_DIST_DIR = path.join(__dirname, 'renderer-dist')

let staticServer = null

function isAllowedNavigation(targetUrl) {
  try {
    const parsedUrl = new URL(targetUrl)

    if (parsedUrl.protocol !== 'http:') {
      return false
    }

    const isLocalHost = parsedUrl.hostname === '127.0.0.1' || parsedUrl.hostname === 'localhost'
    const isKnownPort = parsedUrl.port === '5173' || parsedUrl.port === String(DESKTOP_PORT)

    return isLocalHost && isKnownPort
  } catch {
    return false
  }
}

function contentTypeFor(filePath) {
  const extension = path.extname(filePath).toLowerCase()

  switch (extension) {
    case '.html':
      return 'text/html; charset=utf-8'
    case '.js':
      return 'text/javascript; charset=utf-8'
    case '.css':
      return 'text/css; charset=utf-8'
    case '.svg':
      return 'image/svg+xml'
    case '.json':
      return 'application/json; charset=utf-8'
    case '.png':
      return 'image/png'
    case '.jpg':
    case '.jpeg':
      return 'image/jpeg'
    case '.webp':
      return 'image/webp'
    case '.ico':
      return 'image/x-icon'
    default:
      return 'application/octet-stream'
  }
}

function resolveRendererFile(requestPath) {
  const normalizedPath = decodeURIComponent((requestPath || '/').split('?')[0]).replace(/^\/+/, '')
  const candidatePath = normalizedPath ? path.join(RENDERER_DIST_DIR, normalizedPath) : path.join(RENDERER_DIST_DIR, 'index.html')

  if (normalizedPath && path.extname(normalizedPath) && existsSync(candidatePath)) {
    return candidatePath
  }

  return path.join(RENDERER_DIST_DIR, 'index.html')
}

function readRequestBody(request) {
  return new Promise((resolve, reject) => {
    const chunks = []

    request.on('data', (chunk) => {
      chunks.push(Buffer.from(chunk))
    })
    request.on('end', () => {
      resolve(Buffer.concat(chunks))
    })
    request.on('error', reject)
  })
}

function proxyApiRequest(clientRequest, clientResponse) {
  return readRequestBody(clientRequest)
    .then((requestBody) => {
      const attemptProxy = (targetIndex) => {
        const target = DESKTOP_API_TARGETS[targetIndex]

        if (!target) {
          clientResponse.writeHead(502, {
            'Content-Type': 'application/json; charset=utf-8',
            'Cache-Control': 'no-cache',
          })
          clientResponse.end(JSON.stringify({ message: '后端服务不可用，请先启动后端服务。' }))
          return
        }

        const backendRequest = http.request(
          {
            hostname: target.hostname,
            port: target.port,
            path: clientRequest.url,
            method: clientRequest.method,
            headers: {
              ...clientRequest.headers,
              host: `${target.hostname}:${target.port}`,
            },
          },
          (backendResponse) => {
            clientResponse.writeHead(backendResponse.statusCode ?? 500, backendResponse.headers)
            backendResponse.pipe(clientResponse)
          },
        )

        backendRequest.on('error', () => {
          attemptProxy(targetIndex + 1)
        })

        if (requestBody.length > 0) {
          backendRequest.write(requestBody)
        }

        backendRequest.end()
      }

      attemptProxy(0)
    })
    .catch(() => {
      clientResponse.writeHead(500, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-cache',
      })
      clientResponse.end(JSON.stringify({ message: '桌面端转发请求失败，请稍后重试。' }))
    })
}

function ensureStaticServer() {
  if (isDev) {
    return Promise.resolve()
  }

  if (staticServer) {
    return Promise.resolve()
  }

  staticServer = http.createServer((request, response) => {
    if ((request.url || '').startsWith('/api/')) {
      proxyApiRequest(request, response)
      return
    }

    const filePath = resolveRendererFile(request.url || '/')

    response.writeHead(200, {
      'Content-Type': contentTypeFor(filePath),
      'Cache-Control': 'no-cache',
    })

    createReadStream(filePath).pipe(response)
  })

  return new Promise((resolve, reject) => {
    staticServer.once('error', (error) => {
      if (error.code === 'EADDRINUSE') {
        resolve()
        return
      }
      reject(error)
    })

    staticServer.listen(DESKTOP_PORT, DESKTOP_HOST, () => {
      resolve()
    })
  })
}

function createMainWindow() {
  const mainWindow = new BrowserWindow({
    width: 1560,
    height: 980,
    minWidth: 1280,
    minHeight: 800,
    show: false,
    autoHideMenuBar: true,
    backgroundColor: '#f4f8fb',
    title: 'Campus Trade Ops Workbench',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
    },
  })

  mainWindow.once('ready-to-show', () => {
    mainWindow.show()
  })

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (!isAllowedNavigation(url)) {
      shell.openExternal(url)
      return { action: 'deny' }
    }

    return { action: 'allow' }
  })

  mainWindow.webContents.on('will-navigate', (event, targetUrl) => {
    if (isAllowedNavigation(targetUrl)) {
      return
    }

    event.preventDefault()
    shell.openExternal(targetUrl)
  })

  if (isDev) {
    mainWindow.loadURL(DEV_SERVER_URL)
    return mainWindow
  }

  mainWindow.loadURL(DESKTOP_URL)
  return mainWindow
}

ipcMain.handle('desktop:notify', async (_event, payload) => {
  if (!Notification.isSupported()) {
    return false
  }

  const title = payload?.title?.trim() || 'Campus Trade Ops Workbench'
  const body = payload?.body?.trim() || ''

  new Notification({
    title,
    body,
    silent: false,
  }).show()

  return true
})

app.whenReady().then(async () => {
  await ensureStaticServer()
  createMainWindow()

  app.on('activate', async () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      await ensureStaticServer()
      createMainWindow()
    }
  })
})

app.on('window-all-closed', () => {
  if (staticServer) {
    staticServer.close()
    staticServer = null
  }

  if (process.platform !== 'darwin') {
    app.quit()
  }
})
