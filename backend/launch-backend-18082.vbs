Option Explicit

Dim shell, rootDir, javaExe, jarPath, logPath, command

Set shell = CreateObject("WScript.Shell")
rootDir = CreateObject("Scripting.FileSystemObject").GetParentFolderName(WScript.ScriptFullName)
javaExe = "C:\Program Files\Java\jdk-17\bin\java.exe"
jarPath = rootDir & "\target\campus-trade-backend-1.0.0.jar"
logPath = rootDir & "\backend-live-detached-18082.log"

command = """" & javaExe & """ -jar """ & jarPath & _
  """ --server.port=18082" & _
  " --app.cors.allowed-origins=http://localhost:5173,http://127.0.0.1:5173,http://localhost:5174,http://127.0.0.1:5174" & _
  " --logging.file.name=""" & logPath & """"

shell.CurrentDirectory = rootDir
shell.Run command, 0, False
