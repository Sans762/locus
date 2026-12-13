$ErrorActionPreference = "Stop"
$env:JAVA_HOME = 'D:\New folder\jbr'
$env:GRADLE_USER_HOME = 'D:\DoubleNext\.gradle'
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:ANDROID_SDK_ROOT = 'D:\Android\Sdk'
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"
Set-Location 'D:\DoubleNext'
if (!(Test-Path 'third_party\llama.cpp\include\llama.h')) { & '.\scripts\fetch-dependencies.ps1' }
if (!(Test-Path 'tools\cmake331\cmake\data\bin\cmake.exe') -or !(Test-Path 'tools\python\bin\ninja.exe')) { & '.\scripts\setup-native-tools.ps1' }
& '.\scripts\build-native.ps1'
.\gradlew.bat :core:agent:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-configuration-cache --max-workers=2
if ($LASTEXITCODE -ne 0) { throw "Android build/test/lint failed." }

