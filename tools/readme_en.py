# -*- coding: utf-8 -*-
"""English text for the root README and the per-track READMEs."""

from readme_zh import RULES, CASES


def _en_cat(cat):
    return {
        "加载器与依赖": "Loader and dependencies",
        "模组文件本身": "The mod file itself",
        "Mixin": "Mixin",
        "类加载与链接": "Class loading and linking",
        "注册表与资源": "Registries and resources",
        "存档与地图": "Saves and maps",
        "渲染与图形": "Rendering and graphics",
        "内存与卡死": "Memory and stalls",
        "服务端与客户端": "Server and client",
        "模组生命周期": "Mod lifecycle",
        "Sinytra Connector": "Sinytra Connector",
    }[cat]


RULES_EN = {
    "neoforge.missing_dependency": [
        "the `Missing or unsupported mandatory dependencies` lines",
        "names the missing mod"
    ],
    "neoforge.missing_dependency_generic": [
        "the same dependency mismatch without the listing",
        "same, guessed from context"
    ],
    "neoforge.incompatible_mod": [
        "`Mod ... requires ... which is missing`",
        "version mismatch"
    ],
    "neoforge.dependency_version": [
        "the range in `requires <mod> <range>` is not satisfied",
        "installed, but too old or too new"
    ],
    "fml.duplicate_mod": [
        "`Found duplicate mods`",
        "one modId twice; lists both files"
    ],
    "fml.duplicate_mod_alt": [
        "the older FML wording",
        "same"
    ],
    "loader.invalid_mod_file": [
        "`InvalidModFileException` / `Missing required field ... in dependency` / `found an invalid mod file`",
        "one bad jar stops the whole mods folder"
    ],
    "jar.corrupt": [
        "`zip END header not found` / `invalid CEN header`",
        "half-downloaded jar"
    ],
    "jarjar.missing": [
        "`Unable to resolve ... inside jar`",
        "a dependency missing inside a jar-in-jar"
    ],
    "mixin.apply_failed": [
        "`Mixin apply failed` / `MixinTransformerError`",
        "which mixin, which target, who broke it"
    ],
    "mixin.apply_failed_alt": [
        "the other wording",
        "same"
    ],
    "mixin.transformer_error": [
        "`MixinTransformerError`",
        "same, through the transformer path"
    ],
    "mixin.config_failed": [
        "`Failed to load mixin config`",
        "the mixin config itself is broken"
    ],
    "mixin.crash": [
        "`org.spongepowered.asm.mixin.throwables.MixinException`",
        "thrown from inside a mixin"
    ],
    "mixinextras.version": [
        "`MixinExtras` version not satisfied",
        "MixinExtras too old"
    ],
    "class.noclassdef": [
        "`NoClassDefFoundError: <class>`",
        "which class is missing; attributed by package"
    ],
    "class.classnotfound": [
        "`ClassNotFoundException: <class>`",
        "same, the other route"
    ],
    "class.nosuchmethod": [
        "`NoSuchMethodError`",
        "a method that does not exist, usually a version mismatch"
    ],
    "class.nosuchfield": [
        "`NoSuchFieldError`",
        "same for a field"
    ],
    "registry.missing": [
        "`Unknown registry key` / `Missing registry`",
        "a missing entry, usually from a data pack or mod"
    ],
    "registry.duplicate": [
        "`Duplicate registration`",
        "two mods claiming one id"
    ],
    "datapack.load_failed": [
        "`Failed to load datapack`",
        "a data pack that will not parse"
    ],
    "resourcepack.load_failed": [
        "`Failed to load resource pack`",
        "a resource pack that will not parse"
    ],
    "world.ticking_entity": [
        "`Ticking entity` / `Exception while ticking entity`",
        "a broken entity, with type and coordinates"
    ],
    "world.ticking_block_entity": [
        "`Ticking block entity`",
        "a broken chest, machine or spawner"
    ],
    "world.chunk": [
        "`Region file ... is corrupt/missing` / `has truncated header` / `has an invalid sector`",
        "a broken region file"
    ],
    "world.dataversion": [
        "`Data version ... is newer` / `Unknown data version`",
        "a save from a newer game version"
    ],
    "world.entity_data": [
        "`Failed to load entity data` / `Invalid entity NBT`",
        "invalid NBT in an entity or container"
    ],
    "world.level_load": [
        "`Failed to load level data or datapacks`",
        "the world never started; points at the packs or mods it references"
    ],
    "opengl.unsupported": [
        "`Unsupported OpenGL version` or a version below 3.2",
        "an old driver"
    ],
    "graphics.unsupported_driver": [
        "`GLFW error 65542` (Microsoft Basic Render)",
        "no GPU driver; software rendering"
    ],
    "graphics.glfw_init": [
        "`Failed to initialize GLFW`",
        "no window or GL context"
    ],
    "graphics.context_lost": [
        "`GL context lost` / `Context lost`",
        "the driver dropped the context"
    ],
    "graphics.shader_compile": [
        "`Shader compile error` / `Could not compile shader`",
        "which shader failed"
    ],
    "graphics.shader_pack": [
        "`Failed to load shader pack`",
        "a shader pack that will not load"
    ],
    "graphics.sampler_missing": [
        "`could not find sampler named`",
        "a missing sampler; points at graphics mods or the pack"
    ],
    "graphics.framebuffer": [
        "`Framebuffer is not complete`",
        "an incomplete framebuffer, mostly with shaders"
    ],
    "graphics.mixin_conflict": [
        "`Mixin conflict` / `already transformed`",
        "two optimisation mods patching one method"
    ],
    "graphics.family_conflict": [
        "the other wording for the same family clash",
        "same"
    ],
    "memory.outofmemory": [
        "`java.lang.OutOfMemoryError`",
        "not enough heap; shows the current limit"
    ],
    "watchdog.timeout": [
        "a server tick over the threshold (timed by OBA, not from the log)",
        "which phase stalled, plus the last action"
    ],
    "server.client_class": [
        "`Attempted to load class net/minecraft/client/... for invalid dist DEDICATED_SERVER`",
        "a client-only mod on a server; names the class owner"
    ],
    "server.client_class_notfound": [
        "`ClassNotFoundException: net.minecraft.client.*`",
        "same, the other route"
    ],
    "mod.loading_failed": [
        "`Mod Loading has failed` / `Failed to create mod instance`",
        "the loading phase failed; culprit found from context"
    ],
    "mod.construct_error": [
        "`Failed to complete lifecycle event CONSTRUCT`",
        "a mod constructor threw"
    ],
    "manual.debug_crash": [
        "`Manually triggered debug crash`",
        "not a bug; triggered with F3+C"
    ],
    "connector.intermediary": [
        "intermediary names such as `class_1234` / `method_5678`",
        "a Fabric mod not remapped under Connector"
    ],
    "connector.failure": [
        "Connector's own errors",
        "Connector version or compatibility"
    ],
    "connector.missing_mod": [
        "`Requires ... Fabric API` and similar",
        "a missing Fabric-side dependency"
    ]
}


CASES_EN = [
    ("A missing dependency", "Names what is missing and which version range it wants", "`neoforge.missing_dependency*`"),
    ("A mod built for another version", "Says whether it is too old or wants something newer", "`neoforge.dependency_version` / `incompatible_mod`"),
    ("Duplicate modId", "Lists both files so the old one can be removed", "`fml.duplicate_mod*`"),
    ("One bad jar stops the whole mods folder", "Names the jar and explains the `mandatory` field on 1.20.2~1.20.4", "`loader.invalid_mod_file`"),
    ("A half-downloaded jar", "Suggests downloading it again, with the file name", "`jar.corrupt`"),
    ("A mixin that failed to apply", "Points at the mixin class and the target, and at whoever broke it", "`mixin.*`"),
    ("Class, method or field not found", "Attributed by package; library namespaces stay quiet", "`class.*` plus the noise filter"),
    ("Registry entries missing or duplicated", "Names the registry key and the mods involved", "`registry.*`"),
    ("Data pack or resource pack failed to parse", "Names the pack and the first parse error", "`datapack.*` / `resourcepack.*`"),
    ("A broken entity in the save", "Entity type, coordinates, first line of the exception", "`world.ticking_entity`"),
    ("A broken block entity (chest, machine, spawner)", "Block coordinates and the exception", "`world.ticking_block_entity`"),
    ("A corrupt region file (truncated, bad sector)", "Says which `.mca` and offers restore-from-backup or delete", "`world.chunk`"),
    ("A save from a newer game version", "Explains the DataVersion mismatch; downgrading is not something a mod can fix", "`world.dataversion`"),
    ("Invalid NBT in an entity or container", "Points at that entry and notes it usually follows a removed mod", "`world.entity_data`"),
    ("The world never loaded at all", "Points at the data packs or mods the save references", "`world.level_load`"),
    ("Old GPU driver, software rendering", "Says it is the driver, not a mod", "`opengl.*` / `graphics.unsupported_driver`"),
    ("Shader compile errors, missing samplers, incomplete framebuffer", "Points at graphics mods or the shader pack", "`graphics.shader*` / `sampler_missing` / `framebuffer`"),
    ("Two optimisation mods patching the same method", "Names both sides", "`graphics.mixin_conflict` / `family_conflict`"),
    ("Out of memory", "Shows the current limit and suggests a larger `-Xmx`", "`memory.outofmemory`"),
    ("A server that stopped ticking", "OBA times ticks itself and reports the stalled phase", "`watchdog.timeout`"),
    ("A client-only mod installed on a server", "Names the class and which mod owns it", "`server.client_class*`"),
    ("Fabric mods under Sinytra Connector", "Resolves intermediary names back to the Fabric mod", "`connector.*`"),
    ("An MCreator workspace", "Recognised by its directory and naming patterns, with its own advice", "`McreatorDetector`"),
    ("A crash before OBA itself is constructed", "No window and no report; the next start reads `crash-reports/`", "Shutdown hook plus startup read"),
    ("A normal exit that did capture errors", "The companion window still opens, caption \"errors seen\"", "`capturedErrors` in the handoff"),
    ("A crash inside a native library or a kill from Task Manager", "Falls back to the crash report written this session", "`CrashReporter`"),
    ("A mod that carries other mods inside its jar (jar-in-jar)", "The inner mod counts as its own source and can be blamed like any other", "`ModSource` streaming plus `ModFiles`"),
]


def root(tracks):
    support = "\n".join(
        "| {mc} | {loader} | {java} | `{jar}` |".format(
            mc=t["mc_en"], loader=t["loader_en"].replace("**", ""), java=t["java"], jar=t["jar"])
        for t in tracks.values())

    rules_total = sum(len(rows) for _, rows in RULES)
    blocks = []
    for cat, rows in RULES:
        blocks.append("### %s (%d)\n\n| Rule id | Recognises | Points at |\n|---|---|---|\n%s\n"
                      % (_en_cat(cat), len(rows),
                         "\n".join("| `%s` | %s | %s |" % (rid,
                                  RULES_EN.get(rid, (what, where))[0],
                                  RULES_EN.get(rid, (what, where))[1])
                         for rid, what, where in rows)))
    rules_block = "\n".join(blocks)
    cases = "\n".join("| %s | %s | %s |" % (a, b, c) for a, b, c in CASES_EN)

    return f"""# One BUG Among Us

**Turns a Minecraft crash into one sentence a person can act on.**

It reads three things: the game log, the crash reports, and the jars in `mods/`. Then it gives one
verdict — which mod, how sure, what to do next. It installs no drivers, edits no configs, touches no
mod file.

- Runs on the client and on a dedicated server; with no chat window the verdict goes to the console
- Sixteen version tracks, 1.20.1 through 26.3: separate Forge and NeoForge lines plus three beta Fabric lines
- One jar carries the in-game commands, the command line, and the post-crash window

> **Read-only promise**: OBA only writes its own logs and reports. It will never edit, move, or delete any of your mod files.
>
> **Version note**: This is the **`2.2.1Bate`** build, a test version rather than a stable release. It conflicts with some log-related mods (Duplicate Entity UUID Fix, for example); if you must run them side by side, use `2.1.0`.
>
> **Author's Note**: Because this mod runs with extremely high priority, please do **not** use it on important or live/production servers or saves. The contributors take no responsibility for any impact its high priority may have on other components, or for any other issues or side effects! Using this mod means you agree to and accept any potential instability risks.

## Contents

- [What this is](#what-this-is)
- [Supported versions](#supported-versions)
- [How one error becomes a verdict](#how-one-error-becomes-a-verdict)
- [Collection: logs and crash reports](#collection-logs-and-crash-reports)
- [The mod index](#the-mod-index)
- [Attribution and confidence](#attribution-and-confidence)
- [Rule set](#rule-set)
- [How false positives are kept out](#how-false-positives-are-kept-out)
- [Cross-version support](#cross-version-support)
- [Situations it handles](#situations-it-handles)
- [In-game interface](#in-game-interface)
- [The companion process](#the-companion-process)
- [Command line](#command-line)
- [Lag attribution](#lag-attribution)
- [Memory dumps](#memory-dumps)
- [Configuration](#configuration)
- [Health probe](#health-probe)
- [Mod API](#mod-api)
- [Rule files](#rule-files)
- [Building](#building)
- [Layout](#layout)
- [Known limits](#known-limits)
- [License](#license)

## What this is

A crashed modpack log is long, and the useful part is usually one `Caused by:` line plus a stack.
A human scrolls up, finds the `at` frames that mention a mod's package, and works out which mod that
package belongs to. OBA turns those steps into a fixed pipeline: a rule recognises the kind of error,
the stack frames land on a specific mod, and the two become one sentence plus an issue list.

It does not guess. Every verdict carries its evidence: which rule matched, which log line, which
frame, which jar.

## Supported versions

| Minecraft | Loader | Java | Artifact |
|---|---|---|---|
{support}

1.20.1 is Forge only. From 1.20.2 to 1.21.x every range ships both a Forge and a NeoForge track, and
26.2 ships two. Forge and NeoForge tracks in the same range share the engine code and differ only in
the adapter layer.

## How one error becomes a verdict

1. **Collect**: an appender on log4j2 catches ERROR/FATAL lines; new files in `crash-reports/` come in too.
2. **Index**: scan `mods/*.jar` and build two maps — class name to mod, package prefix to mod.
3. **Match rules**: {rules_total} regex rules run over each line; one log line yields the most specific verdict.
4. **Resolve frames**: every `at` class name is looked up in the index; if that fails, the package prefix gives a shortlist.
5. **Score**: distance from the root cause, rule severity, whether the mod id appears in the log text, whether several frames agree.
6. **Report**: a one-line headline, a culprit card (mod, file, first frame, confidence), an issue list, advice. Console, chat, report file and companion window all read the same data.

## Collection: logs and crash reports

**Why an appender**: reading stdout would need a second process, would miss lines written before a
server's output redirect is set up, and would lose the log level. The appender sees the `Level` and
the logger name before the line is even written.

A few details were learned the hard way:

- Level tests cannot use `level.isInRange(Level.ERROR, Level.ALL)`. In log4j2 the severity integers run
  backwards (FATAL=100, ERROR=200, INFO=400), so that expression means "ERROR through most verbose"
  and counts INFO as an error. The code uses `isMoreSpecificThan(Level.ERROR)`, and only
  `isMoreSpecificThan(Level.FATAL)` counts as fatal.
- Analysis must not run on the appender thread. One very long line combined with a backtracking regex
  can stall all log writing; lines are cut at 4096 characters, the whole rule pass has a two second
  budget, and analysis runs on a single-worker queue.
- It does not read itself: lines starting with `[OBA] ` are skipped, otherwise the report would be
  analysed as a new error.
- Repeats are merged: the same line is analysed once per five seconds, the same verdict is announced
  once per five minutes, and the repeat count is reported with the next announcement.
- Crash reports: a file in `crash-reports/` newer than the session start joins the timeline; if the
  session ends before analysis, the shutdown hook writes a report from it.

## The mod index

The index is what attribution stands on. Each jar is opened once and yields the `modId`, display name,
version, file name, and every `.class` name and package prefix inside it.

Three things are not optional:

- **Do not trust only the loader's file list.** NeoForge hands out paths in a union file system, and
  `Files.isRegularFile` is false for them; relying on it alone indexed 3 of 16 mods. So after the
  loader list the scanner also walks `<game dir>/mods/*.jar` and de-duplicates by path.
- **Keep platform jars out.** Anything under `libraries/`, anything named `neoforge-`, `forge-`,
  `client-extra`, `securejarhandler`, is not a mod. Left in, the verdict points at the loader itself.
- **Do not block startup.** Indexing runs on a background pool (`min(8, cores)`); if the mods folder is
  unchanged (name, size, modification time) it is not scanned again.
- **Read mods that live inside other jars.** A jar-in-jar mod usually sits on a zip file system opened by
  `FileSystems.newFileSystem`, where `Path.toFile()` throws `UnsupportedOperationException`. Everything is
  therefore read as a stream, and a path is used only when it really is a local file; the entry points live
  in `ModFiles` (`isPlainFile`, `contains`, `readAllBytes`), and OBA never opens a zip file system itself.
  Nested mods then count as their own source and can be blamed on their own.

## Attribution and confidence

A frame lands on a mod by one of two routes: the full class name is in the index, or the package prefix
is. When neither works the verdict says "no frame belonged to a mod" and keeps only the rule's advice,
which is better than pinning it on an innocent mod.

Confidence is a weighted sum, not a probability. A frame starts at `0.30 + 0.10 × depth`, is multiplied
by the matched rule's own confidence, and gets +0.85 when it is the root-cause frame (+0.35 for other
frames in the exception chain); frames in library code, or frames matched only by a package fragment,
are discounted by 0.45. Seeing the mod id or file name in the log text adds one more evidence entry.

A score of 2.0 or more reads as "certain", 0.9 as "high", 0.45 as "medium", anything else "low". The
percentage shown in the window is `score / 2.5`, capped at 99% — the score is accumulated weight, not a
probability, so it never claims 100%. Below the lowest band no culprit is named and the verdict says that
no frame belonged to a mod.

## Rule set

{rules_block}

## How false positives are kept out

- **Library namespaces**: a missing class in `org.jetbrains.annotations`, `kotlin`, `com.google`,
  `org.apache`, `io.netty` or `org.slf4j` is not a symptom (plenty of mods forget a `provided`
  dependency). Those stay quiet unless the class starts with `net.minecraft.client.`.
- **Platform jars**: not in the index, so the loader is never the culprit.
- **A sampler name is not a mod**: when a shader reports `could not find sampler named Sampler2`,
  `Sampler2` is a name the shader chose. The rule keeps only the fact that a sampler is missing.
- **Warnings do not write files**: a hit that is warning-level and names no mod is announced once on
  the console and produces no report file, otherwise a per-frame graphics warning leaves one useless
  file per launch.
- **One line, one verdict**: before comparing, leading `Caused by:`, `Exception message:` and
  `Suppressed:` labels are stripped and digits are replaced with placeholders, so the same line with a
  different coordinate or millisecond is not counted twice.

## Cross-version support

**How the tracks are cut**: by "one engine build compiles and behaves the same", not by patch version.
1.20.1 and 1.20.2 differ in both mappings and reobf; NeoForge reworked tick events and moved its
descriptor around 1.20.5; 1.21.1 and 26.2 differ in Java version and build plugin.

**At compile time**:

| Track | Target | Build plugin | Note |
|---|---|---|---|
| 1.20.1 Forge | Forge 47 line | ForgeGradle 6 | reobf required |
| 1.20.2~1.20.4 | Forge 48/49, NeoForge 20.2~20.4 | ForgeGradle 6 / NeoGradle userdev | reobf on the Forge side only |
| 1.20.5~1.20.6 | Forge 50, NeoForge 20.5~20.6 | same | Forge drops reobf; descriptor moves |
| 1.21.1 | Forge 52, NeoForge 21.1 | same | |
| 26.2 | Forge 65, NeoForge 26.2 | ForgeGradle 7 / ModDevGradle 2 | Java 25; ForgeGradle 7 rewrote the DSL |

**Probed at run time** (reflection instead of compile-time constants):

- Tick events: `event.tick.ServerTickEvent$Post` then `event.TickEvent$ServerTickEvent` are tried with
  `Class.forName`; registration goes through `IEventBus.addListener(Class, Consumer)` so nothing is
  registered against the abstract `Event` class, which throws `IllegalArgumentException`.
- Descriptor: three templates (`mods-forge.toml` for Forge, which becomes `mods.toml`, and `mods.toml` or
  `neoforge.mods.toml` on the NeoForge side); the build picks one.
- Client or server: read `FMLEnvironment.dist` or the loader marker in `META-INF`. Never
  `Class.forName("net.minecraft.client.Minecraft")` — on a server that trips `RuntimeDistCleaner`, and
  the resulting error looks exactly like "a client-only mod is installed on a server".

## Situations it handles

| Situation | What OBA does | How |
|---|---|---|
{cases}

## In-game interface

`/oba` is a command tree that mirrors the CLI: `help`, `status`, `report`, `mods`, `mcreator`,
`analyze`, `crash`, `info`, plus two troubleshooting entries: `reindex` drops the index and rescans
`mods/`, and `threads` writes the current thread dump into the report. Every clickable entry carries a `ClickEvent`, so one click runs it.

The chat font is not monospaced: a space is 4 px, a lowercase letter about 6 px, a CJK glyph 9 px and
bold adds 1 px per glyph. A 100-column terminal layout pushed into chat wraps into confetti, so the text
is reflowed by pixel width before it goes to the chat (`GameUi.lines`), and rule lines are collapsed to a
single glyph row.

## The companion process

Some crashes leave no time to speak: a fault inside a native library, a kill from Task Manager, a
failure during mod loading. No line of the game's code runs again, and the verdict printed to chat goes
with it.

OBA starts a second JVM at client startup with `javaw -cp <the same jar>`, main class
`dev.oba.companion.CompanionMain` — no separate executable, no unpacking the UI into a temp directory.
It does one thing: wait for the game process to disappear, read the handoff file, open a window.

| What happened this session | Caption | Window |
|---|---|---|
| No error, normal exit | clean exit | none |
| Errors captured, no crash | errors seen | opens |
| Crash (new crash report, or the handoff says so) | crash | opens and raises itself |
| Crash before OBA is constructed | — | nothing at all |

The handoff goes to `logs/oba-companion/handoff-*.json`: one-line verdict, culprit, issue list with rule
names, timeline, environment, the full report and a Markdown copy of it. The window shows verdict, culprit
and issues on the left; report, plain text, timeline, environment and raw JSON on the right. The report tab
renders Markdown by default (headings, lists, quotes, tables, code blocks) with a small converter written
here plus `JEditorPane` - no third-party parser. The footer has one-click buttons for the report file, the
game log, the newest OBA report, the dump folder and the logs folder; a missing file simply does nothing.
Long command output (`/oba report`, `/oba analyze`, `/oba threads`) goes to this window instead of flooding chat.

The window is frosted glass: a screenshot of what sits behind it, downscaled to a quarter, blurred, tinted, clipped to rounded corners and framed by a soft outer shadow plus a one-pixel highlight edge. Windows has no public backdrop-blur API, so the backdrop is a captured frame, re-taken whenever the window moves.

Switch: `-Doba.companion=off|auto|always` (or `OBA_COMPANION`), default `auto`. To see it without a
crash: `java -cp <jar> dev.oba.companion.CompanionMain --demo`.

## Command line

```text
java -jar oba-mc1.21.1-2.2.1Bate.jar analyze <log or directory>
java -jar oba-mc1.21.1-2.2.1Bate.jar mods <game directory>
java -jar oba-mc1.21.1-2.2.1Bate.jar mcreator <project directory>
java -jar oba-mc1.21.1-2.2.1Bate.jar watch <game directory>
java -jar oba-mc1.21.1-2.2.1Bate.jar version
java -jar oba-mc1.21.1-2.2.1Bate.jar dump --level game
```

`analyze` with no argument reads `logs/latest.log` and `crash-reports/` from the working directory.
Useful switches: `--json` for machine-readable output, `--md` for Markdown, `--lang=zh|en`, `--game-dir`
and `--mods-dir`, `--pick` to narrow the evidence to one mod, `--menu` for the interactive menu, and
`--quiet` to keep only the verdict. Output is coloured; `--color=always|never|auto` controls it, and
redirection turns colour off by itself.

## Lag attribution

Errors leave a stack behind; stutters do not. This section covers that gap with sampling: ignore the log, look at what the server thread is actually running for those few hundred milliseconds.

**The sampling loop.** A daemon thread (`oba-lag`) checks the server thread every 10 ms (the render thread on a client). Only a `RUNNABLE` thread is sampled: one `Thread.getStackTrace()`, then walk down to the first frame that belongs to a mod. No hooks, no agent, no native library.

The interval is jittered by up to 5 ms on purpose. A server tick is 50 ms, so a fixed 10 ms sampler locks onto the tick loop and keeps landing in the same place - the same aliasing problem async-profiler warns about.

**Two modes**, `-Doba.lag.mode=cpu|wall|both`, default `cpu`:

- `cpu`: count `RUNNABLE` samples only - "where did the CPU go".
- `wall`: count `BLOCKED` / `WAITING` / `TIMED_WAITING` too, but only when the stack sits in a mod frame - "who made everyone else wait". Lock contention and async waits are only visible this way.
- `both`: count both.

That is async-profiler's cpu/wall split, translated to a plain-Java stack walk.

**Attribution**, three layers in `ModIndex`:

1. `ProtectionDomain` of the class gives a jar path; the jar name maps back to a mod id - most frames end here;
2. otherwise guess by "does the class name contain a mod id", longest first, so `create` does not claim `createaddition`;
3. otherwise count a miss and report "exact / guessed / unresolved" separately instead of passing a guess off as a verdict.

No `ClassLoader` grouping: mods share one loader, so grouping by it answers nothing.

**When a verdict appears.** A stretch of continuous work longer than 100 ms (`-Doba.lag.stall`) counts as a stall. When it ends, the samples inside it are grouped by mod, the top three are kept (anything under 10% dropped), plus the top three call paths:

```
320 ms (incl. waits) - create 62% / modernfix 21%
create <- flywheel <- modernfix
```

Outside a stall the cost is one state query; a stack is only taken while the thread is actually running.

**Memory side.** Once a second `ThreadMXBean#getThreadAllocatedBytes` is read; when the delta passes 8 MB/s (`-Doba.lag.allocMB`), the mod at the top of the stack is recorded. It says who allocates hard, not who keeps the memory - the latter needs a heap dump grouped by class origin, which is what the dump section is for.

**Optional JFR.** `-Doba.lag.jfr=on` also keeps a rolling JFR recording (last two minutes, memory only). A stall over 500 ms dumps it to `OBADump/jfr-<time>-stall-<ms>.jfr`; `/oba lag jfr` dumps it on demand. It enables `jdk.ExecutionSample`, `jdk.JavaMonitorEnter` and `jdk.ObjectAllocationSample`, which carry the "why did it wait" answer sampling cannot: lock contention, GC, IO. Open the file with the JDK's own JMC.

Off by default: JFR costs something and the files are large. It is worth turning on when you want to hand a recording to someone else.

**Observers.** The sampler does no IO and prints nothing. It notifies subscribers (`LagProfiler.Observer`) on "stall ended" and "allocation spike" only, so the CLI, the in-game view and anything added later reuse one computation.

**Tick duration is measured, not guessed.** The adapter layer now has two callbacks: one records `System.nanoTime()` when a tick starts, the other subtracts it when the tick ends. Forge 1.20.x and NeoForge 20.2-20.4 use `Phase.START`/`Phase.END`, NeoForge 20.5+ uses `ServerTickEvent$Pre`/`Post`, Fabric uses `START_SERVER_TICK`/`END_SERVER_TICK`. On 26.x Forge the event class has moved somewhere this machine could not verify, so those two tracks attach only the end callback and report the gap minus 50 ms, flagged `estimated` and never mixed with measured values.

A rolling window keeps 600 ticks and reports p50/p95/p99 plus the worst one; anything over 55 ms (`-Doba.lag.tick`) becomes a "slow tick" record together with the mods sampled inside that window, 20 kept.

**The flame graph can be exported.** The sampling thread folds each hit into a `modid <- modid` collapsed stack (depth capped at 8) as it runs. `/oba lag flame` in game, or `oba lag flame`, writes two files:

```
<game dir>/OBAlag/OBAlag20261125-231845.md
<game dir>/OBAlag/OBAlag20261125-231845.json
```

The Markdown is for people: tick percentiles, slow ticks, stall segments, and a text flame graph drawn with indentation and percentages. The JSON is for tools: each row in `flame.rows` is one rectangle with `d`/`o`/`w`/`c`/`l` for depth, offset and width in thousandths, sample count and label - the same width-by-count idea speedscope's `sampled` profile uses, with deliberately short keys so a few hundred rows stay small.

Writing the files also opens the companion window: first tab is the same rectangles painted as coloured blocks (hover shows "label - samples - percent", labels are skipped under 60 px), second tab is the Markdown itself. Closing the window leaves the files alone.

**Where to look.** `/oba lag`, `/oba lag reset`, `/oba lag jfr`, `/oba lag alloc`, `/oba lag flame`; allocation spikes are attributed per mod, and `/oba lag alloc` prints who allocates most in game; `oba lag` on the command line (`lg` for short). The output is a status line (interval, mode, thread, samples, stalls, worst stall, JFR), tick percentiles, attribution counts, the last stall with its paths, the allocation spike, and the cumulative top five.

**What is deliberately not here:**

- **The flame graph is a collapsed stack, not a timeline.** What is kept is "stack -> sample count", not a timestamp per sample, so it cannot show spark's per-time-slice view or let you click into one specific stall. For a timeline, turn JFR on.
- **No `AsyncGetCallTrace`.** That is a JVM internal; `getStackTrace()` only samples at safepoints, so very short hot spots get smoothed away. Jitter reduces resonance, not safepoint bias.
- **No Mixin hooks, no Java Agent instrumentation.** The former needs per-version Mixin configs; the latter asks players for `-javaagent` plus a separate agent jar, which fights the "drop it in `mods/`" shape. For per-call attribution a JFR recording is cheaper than a home-grown agent.
- **26.x Forge cannot see the tick start.** `TickEvent` is not in the `forge-26.x` userdev jar this machine has, and hard-coding the type would break those two tracks, so they attach only the end callback and estimate the duration from the gap.

References: spark for the sampling-plus-threshold shape, async-profiler for cpu/wall modes and jitter, JFR for the event model, Observable for the subscriber-style output. None of them is vendored - OBA ships only its own code.

## Memory dumps

Most crashes can be explained from the log alone. One family cannot: the heap fills up until an OOM, the game wedges
inside a native library, or memory never comes back down after a collection. What you need there is the process memory
itself, and the tools that can read it are things like WinDbg. OBA does one thing on that road: it captures the scene in
a standard format and hands it to whoever knows how to read it.

### Three ways to trigger it

| Who | How | When it fits |
|---|---|---|
| JVM flag | `-Doba.dump=always` | chasing a slow memory climb; you get a baseline right at startup |
| The engine itself | on a captured fatal error, or when the heap stays above the threshold after several collections | keep the scene automatically, no need to be quick |
| By hand | `/oba dump` in game, `oba dump` on the command line, `ObaDump.capture("reason")` in code | you are looking at the problem right now |

### Levels

These are real Windows minidumps written through `dbghelp!MiniDumpWriteDump`, so WinDbg and Visual Studio open them
directly.

| Level | Contents | Rough size | Good for |
|---|---|---|---|
| `threads` | thread stacks, module list, handles | a few MB | who waits on a lock, which thread burns the CPU |
| `game` (default) | the above plus data segments, process/thread data, memory referenced from stacks | tens of MB | objects the game and the mods actually hold |
| `full` | the whole address space plus a Java heap (`.hprof`) | hundreds of MB to over a gigabyte | object graphs (`!dumpheap`, MAT) |

Only `full` writes a Java heap as well; the other two levels exist precisely to stay small.
Measured on a NeoForge 1.21.1 server with a 2 GB heap: `threads` came out at about 1 MB and `game` at about 8 MB. Capping the heap at 1 GB and running `full` produced an 878 MB `.dmp` plus a 386 MB `.hprof`; a client with a modpack will be larger.

### Configuration

The first run writes `OBADump/dumpconfig`, plain `key=value` lines you can edit:

```ini
enabled=true        # master switch; false disables all three paths
level=game          # threads / game / full
format=both         # minidump / heap / both
keep=3              # how many sets to keep, oldest removed first
on_crash=true       # write automatically on a captured fatal error
on_gc_leak=true     # write when the heap looks like it is leaking
on_request=true     # allow /oba dump and the command line
leak_threshold=0.85 # share of the heap after several collections that counts as a leak
```

`-Doba.dump.level` and `-Doba.dump.format` override the file for one run, and `--level` / `--dump-format` on the
command line only affect that invocation; nothing is written back.

### What you get

```
OBADump/
  dumpconfig                      configuration
  oba-dump-20261105-205130.dmp    minidump
  oba-dump-20261105-205130.hprof  Java heap (full level only)
  oba-dump-20261105-205130.txt    the note: time, reason, level, process and heap facts, mod list, this run's verdict
  oba-dump-helper.ps1             the little script that calls dbghelp; recreated if deleted
```

The note file contains no memory contents, only what this is, how it was produced and what the situation was. In WinDbg,
`!analyze -v` finds the crash point, `~*k` prints every thread stack, `!dumpheap -stat` shows the object census.

### The trade-offs

The upside is concrete: for an OOM, a heap leak, a native crash or a deadlock, the log can only tell you that it
happened. A dump tells you who did it.

The costs are real too:

- **The files are big.** `game` is tens of megabytes, `full` plus the heap is often over a gigabyte. Do not raise `keep`
  on a machine short of disk.
- **Writing pauses the game.** `threads` and `game` take a few hundred milliseconds to a couple of seconds; `full` walks
  the whole address space and can take several seconds, during which the game is stopped.
- **They contain private data.** A dump is a snapshot of process memory: chat text, server addresses, session tokens and
  paths of other programs may be in there. Review it before you share it, and only with somebody you trust. If in doubt,
  drop to `game` or `threads`.
- **It does not work everywhere.** On Windows it relies on `dbghelp.dll`; on Linux and macOS the feature stays off and
  says so in the log. The Java heap export goes through HotSpot's `HotSpotDiagnosticMXBean` and is unavailable on
  non-HotSpot JVMs.

### Two ground rules

- **Nothing is modified.** `MiniDumpWriteDump` is read-only: the system *copies* process memory into a file. OBA does not
  write back, does not change objects, does not touch the heap. The heap export calls `dumpHeap(path, false)` — that
  `false` means "do not run a full GC first", because `true` would actually move the heap.
- **Nothing leaves the machine.** Every file stays in `OBADump/` on this computer. No network requests, no uploads, no
- **A 1000 MB heads-up.** The size is estimated from the heap limit before a capture and you get one line if it may exceed 1000 MB; after writing, if the file really is that big, a second line names the path. Override the threshold with `-Doba.dump.largeMB=`.
  online checks. Whether to hand a dump over is entirely your call.

## Configuration

Everything lives in one file: `<game dir>/config/oba/oba.properties`. It is written on first launch with
comments, and later OBA only appends keys it does not find — values you edited are never overwritten. Save the
file and run `/oba config reload`; no restart needed.

| Key | Default | What it does |
| --- | --- | --- |
| `enabled` | `true` | Master switch. Off means OBA does nothing at all |
| `diag.log` | `true` | Attach to the game log. Off leaves only manual commands |
| `diag.log.fatalOnly` | `false` | Only look at fatal errors, skip plain ERROR lines |
| `diag.probe` | `true` | Master switch for the health probe |
| `diag.probe.delay` / `interval` | `120` / `600` | Seconds until the first probe, then between re-checks (0 = once) |
| `lag.enabled` | `true` | Lag attribution sampler |
| `lag.mode` | `cpu` | `cpu` counts runnable time, `wall` counts waiting too |
| `lag.stall` | `100` | Milliseconds of continuous work before it counts as a stall |
| `lag.tick` | `55` | Ticks slower than this are recorded |
| `lag.allocMB` | `8` | Allocation per second that counts as a spike |
| `lag.jfr` | `false` | Write a `.jfr` recording on big stalls |
| `companion.mode` | `auto` | Companion window after a crash: `auto` / `always` / `never` |
| `companion.glass` | `true` | Frosted-glass look. Off gives an opaque window (steadier over RDP) |
| `companion.autoclose` | `0` | Close the window after N seconds, 0 = never |
| `dump.enabled` | `false` | Master switch for memory dumps |
| `dump.level` | `game` | `threads` / `game` / `full` |
| `dump.format` | `minidump` | `minidump` / `heap` / `both` |
| `dump.keep` | `5` | How many dump sets to keep |
| `dump.on_crash` / `on_gc_leak` / `on_request` | `true` / `true` / `true` | The three triggers |
| `dump.large_mb` | `1000` | Warn before writing something bigger than this |
| `report.onExit` | `true` | Write a report when the game exits |
| `report.minSeverity` | `warn` | Issues below this level are left out of reports |
| `rules.enabled` | `true` | Rule pack switch |
| `rules.dir` | `config/oba/rules` | Where the TSV files live |
| `api.enabled` | `true` | Accept reports from other mods |
| `api.maxReports` | `200` | Cap per session |

Command line beats the file: `-Doba.dump.level=full`, `-Doba.lag.mode=wall`, `-Doba.companion.glass=false`
override for one run without touching the file. The old `OBADump/dumpconfig` is imported on first launch and
then ignored.

## Health probe

Logs have a blind spot: JVM-level trouble (a heap that is too small, the wrong collector, a deadlock, a native
crash) shows up as a single `OutOfMemoryError` or not at all. So instead of waiting, OBA looks for itself:

| Check | What it reads | When it complains |
| --- | --- | --- |
| Heap | `-Xmx` and current usage | limit < 1024 MB is fatal, < 2048 MB is a warning, ≥ 90% used is a warning |
| Collector | `GarbageCollectorMXBean` names and pauses | Serial / MarkSweep warns; average pause ≥ 200 ms warns; Metaspace ≥ 85% warns |
| Deadlock | `ThreadMXBean.findDeadlockedThreads()` | any cycle is fatal, with threads and locks named |
| Lock contention | BLOCKED thread count | ≥ 8 warns |
| Access transformers | `META-INF/accesstransformer.cfg` in each jar | two or more mods using `+f` / `-f` is an error |
| Native crashes | `hs_err_pid*`, `replay_pid*` in the game dir | fatal, with the `SIGSEGV` / `# EXCEPTION` lines quoted |
| Duplicate mods | the same mod id in more than one jar | error |
| Mod count | how many mods were indexed | ≥ 400 warns, and suggests a bigger heap |

The first probe runs 120 s after the game starts, then every 10 minutes. Each run writes `logs/oba-health-*.txt`
and prints the headline findings to chat. `/oba probe` runs one immediately, `/oba probe save` writes it out,
and `oba probe` does the same from a terminal.

**On AT conflicts**: this is a common startup failure on 1.21+. NeoForge merges every mod's access transformers;
if two mods force the same field in opposite directions (`public` vs `public+f`), the merge throws
`Invalid AT final conflicts` and the normal log says nothing about who did it — only the launcher log's
`Caused by` points at `AccessTransformerList.loadAT`. The probe lists every jar with `+f` up front, and the
`at.final_conflicts` rule names the file.

## Mod API

A mod can report its own failures instead of waiting for an unreadable stack to appear in the log. The API lives
in `dev.oba.api`, has no third-party dependencies, and is a no-op when OBA is absent:

```java
ObaApi.failure("mymod", throwable, "while loading recipes");
ObaApi.note("mymod", "config missing, fell back to defaults");
```

The full contract (method table, five rules, compatibility) is in [docs/mod-api.md](docs/mod-api.md). In game,
`/oba api` lists what came in; from a terminal, `oba api`.

## Rule files

The rule pack is the layer you can extend without rebuilding: plain TSV files in
`<game dir>/config/oba/rules/`, reloaded with `/oba rules reload`. The four files ship inside the jar: on
first start any missing one is written out from the jar and the log says so, existing files are left alone,
so an upgrade never overwrites your edits. Empty the directory to get the shipped copies back on the next
start; set `rules.enabled=false` to turn the layer off entirely.

| File | Columns | Purpose |
| --- | --- | --- |
| `skip.tsv` | scope / regex / reason | drop a line (`line`) or a message (`msg`) |
| `dict.tsv` | source / translation | phrase replacement, runs before rules |
| `rules.tsv` | regex / replacement / id / note | turn one log line into a sentence |
| `mask.tsv` | regex / replacement | hide coordinates, millisecond counts and similar noise |

Order is skip → dict → rules → mask, first match wins. `oba rules translate <log>` writes a translated
`*.zh.log`, and `/oba rules` shows how many rows are loaded. The format matches the separately maintained
obalang pack, so its TSVs can be dropped in as-is.

## Building

```bash
./gradlew jar            # jar into dist/
pwsh tools/build-all.ps1 # every track
```

JDK 17 for 1.20.1 and the Forge 1.20.2~1.20.4 tracks, 21 for NeoForge 1.20.5+ and Forge 1.20.5+, 25 for
26.2. The first build downloads from `maven.neoforged.net` and `maven.minecraftforge.net`; behind a proxy
add `systemProp.https.proxyHost/Port` to `gradle.properties`.

## Layout

```text
engine/main/java/dev/oba/
├── core/      rules, attribution, reports, strings
├── mod/       in-game commands, chat layout, collector, companion launcher
├── cli/       command line entry point
├── companion/ the post-crash window (second JVM, same jar)
└── loader/    loader-agnostic interfaces
src/loader/{{forge,neoforge,forge262}}/  per-track adapters
versions/<track>/                       self-contained build directory per track
```

## Known limits

- A crash before OBA is constructed (mod discovery or dependency checks) produces neither a window nor
  a report; the next start reads `crash-reports/` and catches up.
- Attribution needs frames or rules. An NPE whose four frames all sit in Minecraft's own code gets
  advice, not a mod name.
- The watchdog depends on tick events. When neither `ServerTickEvent$Post` nor `TickEvent$ServerTickEvent` can be found it logs one warning and disables hang detection; everything else keeps working. All nine tracks currently find one.
- 26.1 and 26.3 are not packaged.
- A NeoForge 26.2 server logs its own appender errors (netty cannot find the kqueue/epoll native
  library). OBA does not treat that as a crash, but the lines are in the log.

## License

GPL-3.0-only.

The companion window ships with **Youai Warcraft Rounded** (有爱魔兽圆体) by 水韬 / Youai, a Chinese typeface whose licence allows commercial use. Two weights are bundled: Medium below 125% display scaling and Bold above it. Thanks to the author for releasing it free of charge.

Other credits live in `LICENSE` and the commit history.
"""
