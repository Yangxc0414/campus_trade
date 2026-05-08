const { contextBridge, ipcRenderer } = require('electron')

contextBridge.exposeInMainWorld('desktopShell', {
  isDesktop: true,
  platform: process.platform,
  notify: (title, body) => ipcRenderer.invoke('desktop:notify', { title, body }),
})
