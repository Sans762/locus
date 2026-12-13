$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$repo = Join-Path $root "third_party\llama.cpp"
$commit = "6790357d4f99d81e3ead72b4e7f64e33467d6066"
if (!(Test-Path (Join-Path $repo ".git"))) {
    New-Item -ItemType Directory -Force (Split-Path $repo -Parent) | Out-Null
    git init $repo
    git -C $repo remote add origin https://github.com/ggml-org/llama.cpp.git
}
git -C $repo fetch --depth 1 origin $commit
if ($LASTEXITCODE -ne 0) { throw "Could not fetch pinned llama.cpp commit." }
git -C $repo checkout --detach FETCH_HEAD
if ((git -C $repo rev-parse HEAD).Trim() -ne $commit) { throw "llama.cpp commit does not match DEPENDENCIES.lock." }
Copy-Item (Join-Path $repo "LICENSE") (Join-Path $root "third_party\licenses\llama.cpp-LICENSE") -Force
