# 构建全部 13 条可构建轨道的 jar，并把这次真正产出的那份收进 dist/。
#
# 用法：pwsh tools/build-all.ps1
# 三条 Fabric 轨道（26.1.2-fabric / 26.2-fabric / 26.3-fabric）不在表里：
# 26.x 的 version json 没有 client_mappings，Yarn 是空的，Loom 现在解不出映射。
# 等那边有映射了再把它们加回来。
param([switch]$Online, [string]$Only)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$dist = Join-Path $root 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null

$z17 = 'C:\Program Files\Zulu\zulu-17'
$z21 = 'C:\Program Files\Zulu\zulu-21'
$z25 = 'D:\jdk\zulu25.36.205-ca-jdk25.0.4.1-win_x64'

# 版本 / 用哪个 JDK / 需不需要镜像 init 脚本 / 要不要 offline
$tracks = @(
    @{ name = '1.21.1-neoforge';        java = $z21; mirror = $false; offline = $false },
    @{ name = '1.20.2-1.20.4-neoforge'; java = $z17; mirror = $true;  offline = $false },
    @{ name = '1.20.5-1.20.6-neoforge'; java = $z21; mirror = $true;  offline = $false },
    @{ name = '1.20.1-forge';           java = $z17; mirror = $false; offline = $false },
    @{ name = '1.20.2-1.20.4-forge';    java = $z17; mirror = $false; offline = $false },
    @{ name = '1.20.5-1.20.6-forge';    java = $z21; mirror = $false; offline = $false },
    @{ name = '1.21.1-forge';           java = $z21; mirror = $false; offline = $false },
    @{ name = '26.1.2-neoforge';        java = $z25; mirror = $true;  offline = $false },
    @{ name = '26.1.2-forge';           java = $z25; mirror = $false; offline = $false },
    @{ name = '26.2-neoforge';          java = $z21; mirror = $false; offline = $false },   # Gradle 8.14.3 跑不了 Java 25
    @{ name = '26.2-forge';             java = $z25; mirror = $false; offline = $false },
    @{ name = '26.3-neoforge';          java = $z25; mirror = $true;  offline = $false },
    @{ name = '26.3-forge';             java = $z25; mirror = $false; offline = $false }
)

$results = @()
$failed = @()
foreach ($t in $tracks) {
    if ($Only -and $t.name -notlike $Only) { continue }
    $d = Join-Path $root "versions/$($t.name)"
    $env:JAVA_HOME = $t.java
    $env:GRADLE_OPTS = "-Dorg.gradle.java.home=`"$($t.java)`""
    # 26.2-neoforge 的 Gradle 是 8.14.3，自己不能跑在 Java 25 上；Gradle 用 21，
    # 编译仍走 gradle.properties 里的 org.gradle.java.installations.paths 找 zulu25。
    if ($t.name -eq '26.2-neoforge') { Remove-Item Env:GRADLE_OPTS -ErrorAction SilentlyContinue }

    # ForgeGradle 6 在 apply 插件时会 HEAD 请求 maven.minecraftforge.net；本机走代理才通，
    # 连不上时这里会无限等（jstack 里是 EnvironmentChecks.testServerConnection）。
    # 这个开关只跳过联网自检，不影响依赖解析与 reobf。
    $gradleArgs = @('-p', $d, 'jar', '--no-daemon', '--console=plain', '-Dnet.minecraftforge.gradle.check.certs=false')
    # 只有表里标了 mirror 的轨道才挂镜像脚本。26.2-neoforge 目录里也躺着一份
    # mirror.init.gradle，但它的依赖是按直连 maven.neoforged.net 缓存的，
    # 挂上镜像后离线解析找不到对应仓库的元数据，会报 No cached version。
    if ($t.mirror -and (Test-Path (Join-Path $d 'mirror.init.gradle'))) { $gradleArgs += @('-I', (Join-Path $d 'mirror.init.gradle')) }
    if (-not $Online) { $gradleArgs += '--offline' }

    Write-Host "════════ $($t.name) ════════"

    # 先把上一轮的产物清掉：构建失败时 build/libs 里还躺着旧 jar，
    # 以前照着「有 jar 就拷」的写法会把旧包当成本次产物发出去
    $libs = Join-Path $d 'build/libs'
    if (Test-Path $libs) {
        Get-ChildItem $libs -Filter '*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
    }
    $startedAt = Get-Date

    # Gradle 偶尔会撞上被排除的端口，重试几次
    $ok = $false
    $exit = -1
    for ($i = 1; $i -le 3; $i++) {
        $out = & (Join-Path $d 'gradlew.bat') @gradleArgs 2>&1
        $exit = $LASTEXITCODE
        if ($out -match 'BindException') {
            Write-Host "  端口冲突，15 秒后重试（第 $i 次）"
            Start-Sleep -Seconds 15
            continue
        }
        break
    }
    if ($exit -eq 0 -and $out -match 'BUILD SUCCESSFUL') { $ok = $true }
    else {
        $out | Select-String -Pattern 'error:|\.java:|What went wrong' | Select-Object -First 8 |
            ForEach-Object { "  $($_.Line.Trim())" }
    }

    # 只认这次构建新写出来的 jar：退出码、BUILD SUCCESSFUL、文件时间三样都对上才算数
    $jar = Get-ChildItem (Join-Path $libs '*.jar') -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTime -ge $startedAt } | Select-Object -First 1
    if ($ok -and $jar) {
        Copy-Item $jar.FullName $dist -Force
    } else {
        $ok = $false
        $failed += $t.name
    }

    $results += [pscustomobject]@{
        版本 = $t.name
        结果 = if ($ok) { 'OK' } else { 'FAIL' }
        产物 = if ($ok) { $jar.Name } else { '' }
        KB = if ($ok) { [int]($jar.Length / 1KB) } else { 0 }
    }
}

Write-Host ""
$results | Format-Table -AutoSize

Write-Host "dist/ 里的产物:"
Get-ChildItem $dist -Filter *.jar | ForEach-Object { "  $($_.Name)  $([int]($_.Length/1KB)) KB" }

if ($failed.Count -gt 0) {
    Write-Host ""
    Write-Host "构建失败：$($failed -join ', ')"
    exit 1
}
