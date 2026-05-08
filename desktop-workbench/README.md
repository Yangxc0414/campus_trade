# Campus Trade 工作台客户端

这个目录是管理员 / 客服专用桌面客户端，保留原有网页管理后台的同时，额外提供一个 `Electron` 外壳来承载新的工作台页面。

## 目录说明

- `main.js`：桌面主进程，负责打开窗口与外链控制
- `preload.js`：向前端暴露桌面能力，目前包含原生通知
- `renderer-dist/`：由 `frontend` 的桌面构建产物生成

## 开发运行

先确保后端可访问，再在当前目录执行：

```powershell
npm install
npm run dev
```

这个命令会：

1. 启动 `frontend` 的桌面模式开发服务器
2. 等待前端就绪后打开 Electron 工作台

## 打包 Windows 安装包

```powershell
npm install
npm run dist:win
```

打包前会自动先构建桌面版前端，再生成 Windows 安装包。
