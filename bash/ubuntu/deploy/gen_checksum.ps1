# SPDX-License-Identifier: MIT
# Copyright (c) 2026 sander

$jarFile = "files/iam-server.jar"
if (-not (Test-Path $jarFile)) {
    Write-Host "错误：未找到文件 $jarFile" -ForegroundColor Red
    exit 1
}

$hash = certutil -hashfile $jarFile SHA256 |
        Select-Object -Skip 1 |
        Select-Object -First 1 |
        ForEach-Object { $_.Trim() }

"$hash  $jarFile" | Out-File -Encoding ASCII files/checksum.txt
Write-Host "√ 校验文件已生成: checksum.txt" -ForegroundColor Green