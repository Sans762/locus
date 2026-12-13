$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $root "tools"
New-Item -ItemType Directory -Force $tools | Out-Null
python -m pip install --disable-pip-version-check --no-cache-dir --target (Join-Path $tools "cmake331") "cmake==3.31.6"
if ($LASTEXITCODE -ne 0) { throw "CMake installation failed." }
python -m pip install --disable-pip-version-check --no-cache-dir --target (Join-Path $tools "python") "ninja==1.13.2"
if ($LASTEXITCODE -ne 0) { throw "Ninja installation failed." }
