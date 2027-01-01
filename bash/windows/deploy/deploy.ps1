# SPDX-License-Identifier: MIT
# Copyright (c) 2026 sander

<#
AM 一键部署脚本（Windows 10 / PowerShell 5.1）
用法:
  powershell -NoProfile -ExecutionPolicy Bypass -File deploy.ps1 -Action install
  powershell -NoProfile -ExecutionPolicy Bypass -File deploy.ps1 -Action status
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet('install', 'start', 'stop', 'restart', 'status', 'uninstall', 'help')]
    [string]$Action = 'install',

    [string]$InstallDir = 'C:\iam',
    [string]$Jar = '',
    [int]$Port = 6577,
    [string]$Profile = 'dev',
    [string]$JavaHome = '',
    [string]$JvmOpts = '-Xms512m -Xmx2048m -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai',
    [string]$ServiceName = 'iam',
    [string]$ConfigDir = '',
    [string]$LogDir = '',
    [switch]$Build,
    [switch]$NoStart,
    [switch]$Purge,
    [switch]$Yes
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version 2.0

$AppName = 'iam'
$JarName = 'iam-server.jar'
$ProjectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..'))
$InstallDir = [IO.Path]::GetFullPath($InstallDir)
if (-not $ConfigDir) { $ConfigDir = Join-Path $InstallDir 'config' }
if (-not $LogDir) { $LogDir = Join-Path $InstallDir 'logs' }
$ConfigDir = [IO.Path]::GetFullPath($ConfigDir)
$LogDir = [IO.Path]::GetFullPath($LogDir)
$PidFile = Join-Path $InstallDir ($AppName + '.pid')
$StateFile = Join-Path $InstallDir 'deploy.json'

function Fail([string]$Message) {
    Write-Host "错误: $Message" -ForegroundColor Red
    exit 1
}

function Info([string]$Message) {
    Write-Host "==> $Message"
}

function Show-Usage {
    Write-Host @'
AM 一键部署脚本（Windows 10）

用法:
  .\deploy.ps1 -Action <install|start|stop|restart|status|uninstall|help> [options]

常用参数:
  -InstallDir PATH     安装目录，默认 C:\iam
  -Jar PATH            指定 JAR；默认查找 core\target\iam-core-*.jar
  -Build               部署前构建（优先系统 mvn，回退 mvnw.cmd）
  -Port PORT           服务端口，默认 6577
  -Profile NAME        Spring profile，默认 dev
  -JavaHome PATH       JDK 17 目录；默认读取 JAVA_HOME 或 java 命令
  -JvmOpts STRING      JVM 参数
  -ConfigDir PATH      配置目录，默认 <InstallDir>\config
  -LogDir PATH         日志目录，默认 <InstallDir>\logs
  -NoStart             安装后不启动
  -Purge               卸载时删除配置、日志和安装目录
  -Yes                 卸载时跳过确认

示例:
  .\deploy.ps1 -Action install
  .\deploy.ps1 -Action install -InstallDir <install-dir> -Port <port> -Build
  .\deploy.ps1 -Action status -InstallDir <install-dir>
  .\deploy.ps1 -Action uninstall -InstallDir <install-dir> -Purge -Yes

说明:
  本脚本只创建后台进程和 PID 文件，不修改注册表、服务或计划任务。
'@
}

function Write-TextFile([string]$Path, [string]$Text) {
    $parent = Split-Path -Parent $Path
    if ($parent -and -not (Test-Path -LiteralPath $parent)) {
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
    }
    $enc = New-Object System.Text.UTF8Encoding($false)
    [IO.File]::WriteAllText($Path, $Text, $enc)
}

function Test-TcpPort([string]$TargetHost, [int]$TargetPort) {
    $client = New-Object Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect($TargetHost, $TargetPort, $null, $null)
        if (-not $iar.AsyncWaitHandle.WaitOne(800, $false)) { return $false }
        $client.EndConnect($iar)
        return $true
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Get-State {
    if (-not (Test-Path -LiteralPath $StateFile)) {
        Fail "未找到部署状态文件: $StateFile（请先执行 install）"
    }
    return (Get-Content -LiteralPath $StateFile -Raw | ConvertFrom-Json)
}

function Resolve-JavaHomeValue {
    if ($JavaHome) {
        $p = Join-Path $JavaHome 'bin\java.exe'
        if (-not (Test-Path -LiteralPath $p)) { Fail "JavaHome 无效，缺少 bin\java.exe: $JavaHome" }
        return ([IO.Path]::GetFullPath($JavaHome))
    }
    if ($env:JAVA_HOME) {
        $p = Join-Path $env:JAVA_HOME 'bin\java.exe'
        if (Test-Path -LiteralPath $p) { return ([IO.Path]::GetFullPath($env:JAVA_HOME)) }
    }
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if (-not $cmd) { Fail '未找到 java.exe，请安装 JDK 17 或使用 -JavaHome 指定' }
    $javaPath = $cmd.Path
    return (Split-Path -Parent (Split-Path -Parent $javaPath))
}

function Get-JavaVersionText([string]$JavaExe) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $JavaExe
    $psi.Arguments = '-version'
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true
    $proc = [System.Diagnostics.Process]::Start($psi)
    $stdout = $proc.StandardOutput.ReadToEnd()
    $stderr = $proc.StandardError.ReadToEnd()
    $proc.WaitForExit()
    return ($stdout + $stderr)
}

function Assert-Java17([string]$JavaHomeValue) {
    $javaExe = Join-Path $JavaHomeValue 'bin\java.exe'
    $output = Get-JavaVersionText $javaExe
    $major = 0
    if ($output -match 'version "1\.(\d+)') {
        $major = [int]$Matches[1]
    } elseif ($output -match 'version "(\d+)') {
        $major = [int]$Matches[1]
    }
    if ($major -gt 0 -and $major -lt 17) {
        Fail "需要 JDK 17+，当前为 Java ${major}: ${JavaHomeValue}"
    }
}

function Find-Jar {
    $targetDir = Join-Path $ProjectRoot 'core\target'
    $candidates = Get-ChildItem -Path $targetDir -Filter 'iam-core-*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notlike '*.original' } |
        Sort-Object LastWriteTime -Descending
    if (-not $candidates) { return $null }
    return $candidates[0].FullName
}

function Invoke-MavenBuild {
    # 优先系统 mvn：项目内 mvnw.cmd 在缺少 .mvn/wrapper/maven-wrapper.jar 时
    # 会尝试联网下载（离线/受限网络下直接失败），不应作为首选。
    $mvn = $null
    $cmd = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if (-not $cmd) { $cmd = Get-Command mvn -ErrorAction SilentlyContinue }
    if ($cmd) {
        $mvn = $cmd.Path
    } else {
        $mvnw = Join-Path $ProjectRoot 'mvnw.cmd'
        $wrapperProps = Join-Path $ProjectRoot '.mvn\wrapper\maven-wrapper.properties'
        $wrapperJar = Join-Path $ProjectRoot '.mvn\wrapper\maven-wrapper.jar'
        if ((Test-Path -LiteralPath $mvnw) -and (Test-Path -LiteralPath $wrapperProps) -and (Test-Path -LiteralPath $wrapperJar)) {
            $mvn = $mvnw
        }
        if (-not $mvn) { Fail '未找到可用的 Maven：请安装 mvn 到 PATH，或补全 .mvn/wrapper（maven-wrapper.properties + maven-wrapper.jar）' }
    }
    Info "构建 $AppName（-DskipTests package）"
    # 构建期必须用 JDK17：本机默认 JAVA_HOME 可能指向旧版 JDK，直接 mvn 会编译失败
    $prevJavaHome = $env:JAVA_HOME
    try {
        $env:JAVA_HOME = Resolve-JavaHomeValue
        Push-Location $ProjectRoot
        try {
            # Out-Host 关键：直接写主机，避免 mvn 的 stdout 混入本函数返回值，
            # 否则 Resolve-JarPath 会收到「Maven 日志 + JAR 路径」的数组，Assert-JarFile 报路径非法字符。
            & $mvn -DskipTests package | Out-Host
            if ($LASTEXITCODE -ne 0) { Fail "Maven 构建失败，退出码 $LASTEXITCODE" }
        } finally {
            Pop-Location
        }
    } finally {
        $env:JAVA_HOME = $prevJavaHome
    }
}

function Resolve-JarPath {
    if ($Jar) {
        if (-not (Test-Path -LiteralPath $Jar)) { Fail "JAR 不存在: $Jar" }
        return (Resolve-Path -LiteralPath $Jar).Path
    }
    $found = Find-Jar
    if ($Build -or -not $found) {
        Invoke-MavenBuild
        $found = Find-Jar
    }
    if (-not $found) { Fail '未找到 core\target\iam-core-*.jar，请使用 -Jar 指定' }
    return $found
}

function Assert-JarFile([string]$Path) {
    # 构建刚结束时 Maven 可能仍持有 JAR 句柄（Windows 下重命名/写入窗口期），
    # 直接 OpenRead 会抛 "路径中具有非法字符"。短重试等句柄释放。
    $lastErr = $null
    for ($i = 0; $i -lt 10; $i++) {
        try {
            $fs = [IO.File]::OpenRead($Path)
            try {
                $buf = New-Object byte[] 2
                $n = $fs.Read($buf, 0, 2)
                if ($n -lt 2 -or $buf[0] -ne 0x50 -or $buf[1] -ne 0x4B) {
                    Fail "文件不是合法 JAR/ZIP: $Path"
                }
                return
            } finally {
                $fs.Close()
            }
        } catch {
            $lastErr = $_
            Start-Sleep -Milliseconds 500
        }
    }
    Fail ("无法读取 JAR: $Path（" + $lastErr.Exception.Message + "）")
}

function Get-ProcessCommandLine([int]$ProcessId) {
    try {
        $p = Get-CimInstance Win32_Process -Filter ("ProcessId=" + $ProcessId) -ErrorAction SilentlyContinue
        if ($p) { return [string]$p.CommandLine }
    } catch {
        return ''
    }
    return ''
}

function Get-RunningProcessId {
    if (-not (Test-Path -LiteralPath $PidFile)) { return $null }
    $raw = (Get-Content -LiteralPath $PidFile -Raw).Trim()
    if (-not $raw) { return $null }
    $procId = 0
    if (-not [int]::TryParse($raw, [ref]$procId)) { return $null }
    $p = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if (-not $p) { return $null }
    $cmdLine = Get-ProcessCommandLine $procId
    if ($cmdLine -and ($cmdLine -notlike ('*' + $InstallDir + '*')) -and ($cmdLine -notlike ('*' + $JarName + '*'))) {
        Write-Host "警告: PID $procId 不是本部署进程，忽略 PID 文件" -ForegroundColor Yellow
        return $null
    }
    return $procId
}

function Backup-Current {
    $stamp = Get-Date -Format 'yyyyMMdd_HHmmss'
    $dir = Join-Path $InstallDir ('backup\' + $stamp)
    New-Item -ItemType Directory -Path $dir -Force | Out-Null
    if (Test-Path -LiteralPath $ConfigDir) {
        Copy-Item -LiteralPath $ConfigDir -Destination (Join-Path $dir 'config') -Recurse -Force
    }
    $installedJar = Join-Path $InstallDir $JarName
    if (Test-Path -LiteralPath $installedJar) {
        Copy-Item -LiteralPath $installedJar -Destination (Join-Path $dir $JarName) -Force
    }
    if (Test-Path -LiteralPath $StateFile) {
        Copy-Item -LiteralPath $StateFile -Destination (Join-Path $dir 'deploy.json') -Force
    }
    Info "已备份到 $dir"
}

function Write-DeployConfig([string]$JavaHomeValue, [string]$JarPath, [string]$FullJvmOpts) {
    $conf = @"
# $AppName 服务配置（由 deploy.ps1 生成）
JAVA_HOME=`"$JavaHomeValue`"
JVM_OPTS=`"$FullJvmOpts`"
APP_OPTS=`"--spring.profiles.active=$Profile --server.port=$Port`"
APP_DIR=`"$InstallDir`"
LOG_DIR=`"$LogDir`"
SERVICE_NAME=`"$ServiceName`"
"@
    Write-TextFile (Join-Path $ConfigDir ($AppName + '.conf')) $conf
}

function Show-LogTail {
    $outLog = Join-Path $LogDir ($AppName + '.out.log')
    $errLog = Join-Path $LogDir ($AppName + '.err.log')
    foreach ($f in @($errLog, $outLog)) {
        if (Test-Path -LiteralPath $f) {
            Write-Host "--- $f (最后 40 行) ---"
            Get-Content -LiteralPath $f -Tail 40
        }
    }
}

function Start-App {
    $state = Get-State
    $running = Get-RunningProcessId
    if ($running) {
        Info "已在运行，PID $running"
        return
    }
    $effectivePort = [int]$state.Port
    if (Test-TcpPort -TargetHost '127.0.0.1' -TargetPort $effectivePort) {
        Fail "端口 $effectivePort 已被其他进程占用"
    }
    $javaHomeValue = [string]$state.JavaHome
    $javaExe = Join-Path $javaHomeValue 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $javaExe)) { Fail "java.exe 不存在: $javaExe" }
    if (-not (Test-Path -LiteralPath $state.JarPath)) { Fail "JAR 不存在: $($state.JarPath)" }
    New-Item -ItemType Directory -Path $LogDir -Force | Out-Null
    $outLog = Join-Path $LogDir ($AppName + '.out.log')
    $errLog = Join-Path $LogDir ($AppName + '.err.log')
    $javaArgs = @()
    foreach ($item in ([string]$state.JvmOpts -split '\s+')) {
        if ($item) { $javaArgs += $item }
    }
    $javaArgs += '-jar'
    $javaArgs += ('"' + [string]$state.JarPath + '"')
    $javaArgs += ('--spring.profiles.active=' + [string]$state.Profile)
    $javaArgs += ('--server.port=' + [string]$state.Port)
    Info "启动 $AppName（端口 $effectivePort）"
    $proc = Start-Process -FilePath $javaExe -ArgumentList $javaArgs -WorkingDirectory $InstallDir `
        -RedirectStandardOutput $outLog -RedirectStandardError $errLog -WindowStyle Hidden -PassThru
    Set-Content -LiteralPath $PidFile -Value $proc.Id -Encoding ASCII
    for ($i = 0; $i -lt 120; $i++) {
        Start-Sleep -Seconds 1
        $p = Get-Process -Id $proc.Id -ErrorAction SilentlyContinue
        if (-not $p) {
            Show-LogTail
            Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue
            Fail "进程已退出，启动失败"
        }
        if (Test-TcpPort -TargetHost '127.0.0.1' -TargetPort $effectivePort) {
            Info "已启动，PID $($proc.Id)，端口 $effectivePort"
            return
        }
    }
    Show-LogTail
    Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue
    Fail "端口 $effectivePort 在 120 秒内未监听"
}

function Stop-App {
    $procId = Get-RunningProcessId
    if (-not $procId) {
        Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue
        Info "未运行"
        return
    }
    Info "停止 PID $procId"
    Stop-Process -Id $procId -ErrorAction SilentlyContinue
    try { Wait-Process -Id $procId -Timeout 20 -ErrorAction Stop } catch { }
    if (Get-Process -Id $procId -ErrorAction SilentlyContinue) {
        Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    }
    Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue
    Info "已停止"
}

function Invoke-Install {
    New-Item -ItemType Directory -Path $InstallDir, $ConfigDir, $LogDir -Force | Out-Null
    $javaHomeValue = Resolve-JavaHomeValue
    Assert-Java17 $javaHomeValue
    $resolvedJar = Resolve-JarPath
    Assert-JarFile $resolvedJar

    if (Get-RunningProcessId) { Stop-App }
    Backup-Current

    $installedJar = Join-Path $InstallDir $JarName
    Copy-Item -LiteralPath $resolvedJar -Destination $installedJar -Force
    $fullJvmOpts = (($JvmOpts.Trim()) + ' -Dnacos.client.snapshot.path=' + (Join-Path $InstallDir 'nacos\config'))
    Write-DeployConfig $javaHomeValue $installedJar $fullJvmOpts

    $state = [ordered]@{
        AppName     = $AppName
        InstallDir  = $InstallDir
        JarPath     = $installedJar
        Port        = $Port
        Profile     = $Profile
        JavaHome    = $javaHomeValue
        JvmOpts     = $fullJvmOpts
        ServiceName = $ServiceName
        ConfigDir   = $ConfigDir
        LogDir      = $LogDir
    }
    Write-TextFile $StateFile ($state | ConvertTo-Json -Depth 4)
    Info "已部署 JAR: $installedJar"
    Info "配置: $(Join-Path $ConfigDir ($AppName + '.conf'))"

    if (-not $NoStart) {
        Start-App
    } else {
        Info "已跳过启动（-NoStart）"
    }
}

function Show-Status {
    $effectivePort = $Port
    $effectiveInstall = $InstallDir
    if (Test-Path -LiteralPath $StateFile) {
        $state = Get-State
        $effectivePort = [int]$state.Port
        $effectiveInstall = [string]$state.InstallDir
    }
    $procId = Get-RunningProcessId
    Write-Host "安装目录: $effectiveInstall"
    Write-Host "配置目录: $ConfigDir"
    Write-Host "端口: $effectivePort"
    if ($procId) { Write-Host "进程: 运行中 (PID $procId)" } else { Write-Host "进程: 未运行" }
    if (Test-TcpPort -TargetHost '127.0.0.1' -TargetPort $effectivePort) {
        Write-Host "端口 $effectivePort : 监听中"
    } else {
        Write-Host "端口 $effectivePort : 未监听"
    }
}

function Invoke-Uninstall {
    # 先规范化并校验全部待删除路径，再进入确认/停止/删除流程，
    # 避免校验失败时服务已停、前面的目录已删，留下半卸载状态
    $purgeTargets = @()
    if ($Purge) {
        $installRoot = $InstallDir.TrimEnd('\')
        foreach ($path in @($InstallDir, $ConfigDir, $LogDir)) {
            try {
                $full = [IO.Path]::GetFullPath($path).TrimEnd('\')
            } catch {
                Fail "待删除路径非法: $path（$($_.Exception.Message)）"
            }
            # 安全检查：拒绝盘符根目录、过短路径与系统目录
            if ($full -match '^[A-Za-z]:$' -or $full.Length -lt 4 -or
                $full -match '^[A-Za-z]:\\(Windows|Program Files|Program Files \(x86\)|ProgramData|Users)$') {
                Fail "拒绝删除不安全的路径: $full"
            }
            # 与安装目录仅有裸前缀关系时（如 C:\iam 与 C:\iamdata）视为越界，边界必须是 $installRoot\；
            # 安装目录自身允许，配置/日志目录允许位于安装目录之外
            if ($full.StartsWith($installRoot, [StringComparison]::OrdinalIgnoreCase) -and
                $full -ne $installRoot -and
                -not $full.StartsWith($installRoot + '\', [StringComparison]::OrdinalIgnoreCase)) {
                Fail "拒绝删除安装目录之外的路径: $full（必须位于 $installRoot 之下）"
            }
            $purgeTargets += $full
        }
    }
    if (-not $Yes) {
        $answer = Read-Host "确认卸载 $AppName（$InstallDir）？[y/N]"
        if ($answer -notmatch '^[Yy]$') { Write-Host '已取消'; return }
    }
    Stop-App
    if ($Purge) {
        Info "删除安装目录、配置和日志"
        foreach ($full in $purgeTargets) {
            if (Test-Path -LiteralPath $full) {
                Remove-Item -LiteralPath $full -Recurse -Force
            }
        }
    } else {
        Backup-Current
        Info "删除程序文件，保留配置和日志"
        Remove-Item -LiteralPath (Join-Path $InstallDir $JarName) -Force -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath $StateFile -Force -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue
    }
    Info '卸载完成'
}

switch ($Action) {
    'install'   { Invoke-Install }
    'start'     { Start-App }
    'stop'      { Stop-App }
    'restart'   { Stop-App; Start-App }
    'status'    { Show-Status }
    'uninstall' { Invoke-Uninstall }
    'help'      { Show-Usage }
}
