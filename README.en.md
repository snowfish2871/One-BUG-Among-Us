# One BUG Among Us

**Turns walls of Minecraft crash logs into one plain-English answer.**

Honestly, the worst part of a modded crash isn't even the crash—it's staring at a 3,000-line `latest.log` full of `at ...` lines trying to figure out which mod actually broke things. **One BUG Among Us (OBA)** does the log-digging for you. It reads your game log, crash reports, and the jars sitting in `mods/`, then boils it all down to something you can actually act on: who probably caused it, how sure it is, and what to try next.



No drivers installed, no configs messed with, and none of your mod files are ever touched.

- **Works on both clients and servers**: prints right into in-game chat on clients, and falls back cleanly to the console on dedicated servers.
- **13 version tracks**: covers Minecraft 1.20.1 all the way up to 26.3, with separate jars for Forge and NeoForge.
- **All packed into one jar**: in-game commands, a standalone CLI, and a post-crash popup window all live inside the same jar—nothing extra to install.

<img src="docs/banner.svg" alt="One BUG Among Us" width="420">

English | [简体中文](README.md)

> **Read-only promise**: OBA only writes its own logs and reports. It will never edit, move, or delete any of your mod files.
>
> **Version note**: This is the **`2.2.1Bate`** build, a test version rather than a stable release. It conflicts with some log-related mods (Duplicate Entity UUID Fix, for example); if you must run them side by side, use `2.1.0`.
>
> **Author's Note**: Because this mod runs with extremely high priority, please do **not** use it on important or live/production servers or saves. The contributors take no responsibility for any impact its high priority may have on other components, or for any other issues or side effects! Using this mod means you agree to and accept any potential instability risks.

## Contents

- [How to Use It](#how-to-use-it)
- [Supported Versions](#supported-versions)
- [What's New in 2.1.0](#whats-new-in-210)
- [What Changed in 2.2.0Bate](#what-changed-in-220bate)
- [What Changed in 2.2.1Bate](#what-changed-in-221bate)
- [Crashes It Can Catch](#crashes-it-can-catch)
- [In-Game Commands](#in-game-commands)
- [The Post-Crash Popup Window](#the-post-crash-popup-window)
- [Running It Without Minecraft](#running-it-without-minecraft)
- [Under the Hood and Lessons Learned](#under-the-hood-and-lessons-learned)
- [All 52 Built-in Rules](#all-52-built-in-rules)
- [Multi-Version Support and Startup Order](#multi-version-support-and-startup-order)
- [Testing and Building](#testing-and-building)
- [Where Everything Lives](#where-everything-lives)
- [Things It Can't Do Yet](#things-it-cant-do-yet)
- [Thanks](#thanks)
- [License](#license)

## How to Use It

1. **Drop it in as a mod**: Pick the jar that matches your Minecraft version and loader from the table below and toss it into `mods/`. In-game, just type `/oba` for a clickable chat menu. If Minecraft crashes, a separate window pops up after exit with the full breakdown.
2. **Run it standalone from the terminal**: Got someone else's crash log and don't feel like booting up the game? Run the exact same jar with `java -jar` to scan a log folder, list mods, or watch a live instance (see [Running It Without Minecraft](#running-it-without-minecraft)).

Under the hood, OBA works a lot like a seasoned player reading a log by hand: first it matches rules to figure out *what kind* of error happened, then it traces the stack frames back to the mod owning those classes, and finally puts together a one-line summary and a list of issues. **It doesn't guess.** Every verdict brings receipts—the rule that fired, the exact log line, the stack frame, and the jar file.

> **Security Notice**: This mod interacts with the external system—the JAR can be loaded by the game or run outside the game via the command line to read and generate specified data. Because external system interaction features could potentially be abused by other malware, please download the JAR only from official/trusted sources.

## Supported Versions

| Minecraft | Loader | Java | File |
|---|---|---|---|
| 1.20.1 | Forge 47 line (built against 47.4.26) | 17 | `oba-mc1.20.1-forge-2.2.1Bate.jar` |
| 1.20.2 / 1.20.3 / 1.20.4 | Forge 49 line (built against 49.2.13) | 17 | `oba-mc1.20.2-1.20.4-forge-2.2.1Bate.jar` |
| 1.20.2 / 1.20.3 / 1.20.4 | NeoForge 20.2 line (built against 20.2.93) | 17 | `oba-mc1.20.2-1.20.4-neoforge-2.2.1Bate.jar` |
| 1.20.6 (Forge skipped 1.20.5) | Forge 50 line (built against 50.2.14) | 21 | `oba-mc1.20.5-1.20.6-forge-2.2.1Bate.jar` |
| 1.20.5 / 1.20.6 | NeoForge 20.5 line (built against 20.5.21-beta) | 21 | `oba-mc1.20.5-1.20.6-neoforge-2.2.1Bate.jar` |
| 1.21.1 | Forge 52 line (built against 52.1.20) | 21 | `oba-mc1.21.1-forge-2.2.1Bate.jar` |
| 1.21 – 1.21.x | NeoForge 21.1 line | 21 | `oba-mc1.21.1-neoforge-2.2.1Bate.jar` |
| 26.1.2 | Forge 64 line (built against 26.1.2-64.1.6) | 25 | `oba-mc26.1.2-forge-2.2.1Bate.jar` |
| 26.1.2 | NeoForge 26.1.2 line (built against 26.1.2.130) | 25 | `oba-mc26.1.2-neoforge-2.2.1Bate.jar` |
| 26.2 | Forge 26.2 line (built against 26.2-65.1.5) | 25 | `oba-mc26.2-forge-2.2.1Bate.jar` |
| 26.2 | NeoForge 26.2 line (built against 26.2.0.93) | 25 | `oba-mc26.2-neoforge-2.2.1Bate.jar` |
| 26.3 | Forge 66 line (built against 26.3-66.1.9) | 25 | `oba-mc26.3-forge-2.2.1Bate.jar` |
| 26.3 | NeoForge 26.3 line (built against 26.3.0.117) | 25 | `oba-mc26.3-neoforge-2.2.1Bate.jar` |

1.20.1 is Forge-only; every range from 1.20.2 through 26.3 gets both a Forge and a NeoForge build (13 tracks total). Forge and NeoForge builds in the same range share the same core engine and only differ in a thin loader adapter.

## What's New in 2.1.0

Older builds mostly sat around waiting for error logs. Version 2.1.0 fills in the rest—proper config, health checkups, lag hunting, and crash dumps:

- **One nicely commented config file**: Generates `config/oba/oba.properties` on first launch with comments explaining everything. Lag profiling, popups, frosted glass, memory dumps, reports, custom rules, and the mod API all have their own toggle, and you can override any of them for a single launch with `-Doba.xxx`.
- **Active health checks**: No need to wait for a full crash to spot trouble. Run `/oba probe` (works in the CLI too) to check heap usage, GC collectors, Metaspace, deadlocks, `BLOCKED` threads, every jar's Access Transformer, `hs_err_pid*` files, and duplicate mod IDs. It runs on its own 120 seconds after launch and every 10 minutes after that, saving results to `logs/oba-health-*.txt`.
- **Mod API**: Other mods can actively report errors they catch straight to OBA via `dev.oba.api`. Zero third-party dependencies, and if a player doesn't have OBA installed it quietly turns into a no-op. Check `docs/mod-api.md` for details.
- **Hot-reloadable rules**: Drop TSV files into `config/oba/rules/` to tell OBA which lines are junk noise and how to translate specific errors into plain text, then run `/oba rules reload` without restarting. Rules run before attribution: `skip` tosses the line, `mask` scrubs volatile paths and numbers.
- **Lag hunting & flame graphs**: Samples live thread stacks and tracks tick p50, p95, p99, and the worst stutter. `/oba lag flame` draws the collapsed stacks right into the companion window and saves `OBAlag/OBAlag<timestamp>.md|.json`; `/oba lag alloc` ranks which mods are causing allocation spikes.
- **Local memory dumps**: Saves `.dmp` files into `OBADump/` that open straight in WinDbg—pick thread-only, game-memory, or full mode. Triggered by a crash, a suspected GC leak, or manually. Read-only and strictly local; nothing ever gets uploaded.
- **Nicer post-crash window**: Pops up in a separate process after the game closes, renders reports as Markdown by default, and gives you quick buttons along the bottom bar to open the report, game log, OBA log, or dump folder.

## What Changed in 2.2.1Bate

Three things, all of them found right after 2.2.0Bate went out.

- **The rule tables ship in the jar now.** The four `.tsv` files (`skip`, `dict`, `rules`, `mask`) used to live only in the repo, so editing them changed nothing for anyone running the jar. They are bundled now, and the first launch copies them into `config/oba/rules/`, adding only what is missing. A table you edited yourself is never overwritten.
- **Missing-member errors no longer point at the wrong mod.** `NoSuchMethodError`, `NoSuchFieldError`, `NoClassDefFoundError` and `ClassNotFoundException` used to be attributed to whichever mod declared the member. That mod sits upstream in the call chain and owns most of the frames, so frame counting always landed on it — and removing it breaks everything that depends on it. The verdict now follows the first eligible caller frame, names both sides in a note, and says plainly when it cannot tell.
- **The companion window stopped stuttering.** Every repaint redrew the shadow, the frosted backdrop and the sheen in software, a bit over thirty milliseconds a frame. Those layers are now cached into a single image, and the window no longer forces itself to the front every time it wakes. A full repaint went from 36.5 ms to 8–10 ms at 1080p with 150% scaling.

## What Changed in 2.2.0Bate

The version number moves to `2.2.0Bate` here, and attribution, log collection, startup order, and the CLI all got a serious cleanup. Pretty much every bullet below came from an actual bug we hit in real play.

### Smarter blame attribution

- **One incident at a time**: A long log usually has a few minor hiccups before the real crash, and an old error the game recovered from shouldn't take the blame for dying an hour later. OBA now splits logs into separate incidents by root exception (`splitIncidents` / `chooseIncident`) and only scores the main one—frames, rule hits, and mod mentions all stay inside that incident's lines, and the headline comes from the innermost exception in the main chain.
- **No more coin flips when two mods share a class name**: OBA checks the `~[xxx.jar]` hint on the stack frame and `module@version` first. If it still can't tell them apart, it's upfront about it ("likely one of these"), lists all candidate jars as evidence, multiplies confidence by `0.55`, and skips the first-frame bonus.
- **First-frame bonus only for exact hits**: That `+0.85` / `+0.35` top-of-stack bonus now only goes to frames that match an exact class name. Weak package-prefix matches don't get free points just for sitting near the top.
- **Exact frame line numbers**: Evidence points to the stack frame's own line number in the log instead of the exception header.
- **`Suppressed` scored separately**: Suppressed exceptions are scored on their own instead of getting muddled into the main chain.

### Steadier log collection and scheduling

- **No more double counting**: Both the log4j2 appender and the file watcher see the same error. Before, the appender got bare text while the file watcher saw `[time] [thread/level] [logger]` prefixes, so they didn't match and counted the exact same stack twice (in testing, that inflated confidence from 55% straight to 99%). Now the appender adds the same prefix, and both sides deduplicate on the prefix-stripped message within 8 seconds.
- **Long exception chains don't get chopped in half**: The old 4,000-character cap used to slice giant stack traces right down the middle and lose the real root cause at the bottom. The cap is 64,000 characters now, with structured limits—120 frames for the main throwable, 60 per `Caused by`, 30 per `Suppressed` (overflow folds into `... N more`)—so the full chain stays intact.
- **No more dropped half-lines**: Because the file watcher polls on disk, catching a line before its newline finished writing used to drop the first half while advancing the offset past it. Now partial lines wait in a buffer for the next poll to finish them, offsets stay on the first byte of the line, and log rotation/truncation clears stale buffers.
- **Reserved seats for important lines**: The window sets aside 2,000 lines strictly for `ERROR`, `FATAL`, and stack frames so `INFO` spam can never push them out.
- **Clean session separation**: Known crash reports are cleared against this launch's timestamp so exit handling only looks at new reports from *this* run. Triggering a manual `F3+C` crash won't accidentally recycle last session's verdict.
- **Scheduling & config switches actually stick**: `ERROR` lines get debounced, while `FATAL` cuts straight to the front of the line and cancels pending debounces; anything left unanalyzed gets one last pass before exit. `diag.log` is now a true master switch, and `diag.log.fatalOnly`, `report.onExit`, and `report.minSeverity` are respected across collection, scheduling, and file writing.

### CLI touch-ups

Fixed a few annoying CLI quirks: `--json` and `--md` work properly instead of throwing unknown-option errors; `--color=never` won't hang when piped anymore; anything after `--` is no longer treated as a flag; and `Launcher.main` now passes `Cli.run`'s exit code straight out so scripts can check `$LASTEXITCODE`.

## Crashes It Can Catch

Most of the usual modpack and server headaches are covered right out of the box:

| What went wrong | What OBA tells you | How it catches it |
|---|---|---|
| Missing dependency | Names the missing mod and the version range it wants | `neoforge.missing_dependency*` |
| Wrong mod version | Tells you if it's too old or needs a newer version, with the range | `neoforge.dependency_version` / `incompatible_mod` |
| Duplicate mod ID | Lists both files so you can toss the old copy | `fml.duplicate_mod*` |
| One bad jar stops the whole `mods/` folder | Points at the broken jar and notes the `mandatory` field rule on 1.20.2–1.20.4 | `loader.invalid_mod_file` |
| Half-downloaded / corrupt jar | Gives the filename and suggests redownloading it | `jar.corrupt` |
| Mixin failed to apply | Names the mixin, target class, and whoever broke it | `mixin.*` |
| Missing class, method, or field | Blames by package while keeping noisy library namespaces quiet | `class.*` + noise filter |
| Missing or duplicate registry entries | Names the registry key and the mods involved | `registry.*` |
| Broken data pack or resource pack | Names the pack and shows the first parse error | `datapack.*` / `resourcepack.*` |
| Bad ticking entity in a save | Gives entity type, coordinates, and the top error line | `world.ticking_entity` |
| Broken block entity (chest, machine, spawner) | Gives block coordinates and the exception | `world.ticking_block_entity` |
| Corrupt chunk / region file | Names the bad `.mca` file and suggests restoring a backup or deleting it | `world.chunk` |
| Save from a newer Minecraft version | Explains the `DataVersion` mismatch so you don't waste time blaming mods | `world.dataversion` |
| Bad entity or container NBT | Points to the data and notes it usually comes from removing a mod | `world.entity_data` |
| World refuses to load at all | Points to the data packs or mods referenced by the save | `world.level_load` |
| Old GPU driver / software rendering | Calls it out as a driver issue—not a mod's fault | `opengl.*` / `graphics.unsupported_driver` |
| Shader compile errors, missing samplers, bad framebuffers | Points to graphics mods or your shader pack | `graphics.shader*` / `sampler_missing` / `framebuffer` |
| Two optimization mods editing the same method | Names both mods fighting over it | `graphics.mixin_conflict` / `family_conflict` |
| Out of memory (OOM) | Shows your current heap limit and suggests bumping `-Xmx` | `memory.outofmemory` |
| Frozen server (ticks stopped moving) | Times ticks on its own and tells you which phase got stuck | Watchdog (`watchdog.timeout`) |
| Client-only mod on a dedicated server | Names the client class and which mod owns it | `server.client_class*` |
| Fabric mod breaking under Sinytra Connector | Maps intermediary names back to the actual Fabric mod | `connector.*` |
| MCreator-generated workspace | Spots MCreator directory/naming patterns and gives tailored advice | `McreatorDetector` |
| Crash before OBA even initializes | Can't pop up right away; catches up from `crash-reports/` next launch | Shutdown hook + startup catch-up |
| Normal exit, but errors happened earlier | Still opens the companion window with "errors seen" in the banner | `capturedErrors` in handoff JSON |
| Native crash or killed via Task Manager | Falls back to reading crash reports created during that session | `CrashReporter` |
| Nested mods (jar-in-jar) | Indexes inner jars on their own so they can take the blame directly | `ModSource` streaming + `ModFiles` |

> **Author's Note**: This mod has zero intention of discriminating against MCreator or its users.

## In-Game Commands

`/oba` puts the CLI right inside Minecraft's chat bar. Subcommands include `help`, `status`, `report`, `mods`, `mcreator`, `analyze`, `crash`, and `info`, plus the 2.1.0 additions (`probe`, `rules reload`, `lag flame`, `lag alloc`) and two handy troubleshooting ones: `reindex` (wipes the cache and rescans `mods/`) and `threads` (dumps live threads into the report). Anything clickable has a `ClickEvent` attached so you can just click instead of typing commands out.

Fun little annoyance we had to work around: Minecraft's chat font isn't monospaced—a space is 4 px, a lowercase letter is ~6 px, a CJK character is 9 px, and bold adds 1 px per glyph. Shoving a 100-column terminal layout into chat turns it into a mess, so `GameUi.lines` re-wraps everything by pixel width first and squishes divider lines into clean single rows.

## The Post-Crash Popup Window

Some crashes don't give the game a chance to say goodbye—native library crashes, early loading blowups, or getting killed from Task Manager. When that happens, no mod code can run and whatever was in chat is gone.

OBA handles that by launching a tiny second JVM when the client starts (`javaw -cp <same jar>`, running `dev.oba.companion.CompanionMain`). No separate `.exe`, no unpacking UI files into temp folders. It just sits quietly in the background waiting for Minecraft to exit, reads the handoff file, and pops up the window.

| What happened that session | Top banner | Pops up? |
|---|---|---|
| Clean exit, no errors | Clean exit | Nope |
| Caught errors, didn't crash | Errors seen | Yes |
| Crashed (new crash report or flagged in handoff) | Crash | Yes, and jumps to the front |
| Crashed before OBA even constructed | — | Nothing opens |

The game hands off data through `logs/oba-companion/handoff-*.json`: the one-line verdict, culprit card, issue list (with rule names), timeline, environment info, and full report. Left side of the window shows the verdict, culprit, and issues; right side has four tabs for the full report, timeline, environment, and raw JSON.

We also gave the window a frosted-glass backdrop: Windows doesn't expose a public backdrop-blur API to standard Java windows, so OBA screenshots what's behind the window, shrinks it to a quarter size, blurs and tints it, clips rounded corners, and adds a soft shadow plus a 1 px highlight border—refreshing the capture whenever you drag the window around.

You can toggle it with `-Doba.companion=off|auto|always` (or the `OBA_COMPANION` environment variable); default is `auto`. Want to see what the window looks like without breaking your game? Run:

```bash
java -cp <oba.jar> dev.oba.companion.CompanionMain --demo
```

## Running It Without Minecraft

The same jar doubles as a handy terminal tool—great for checking a friend's logs or hooking into scripts:

```bash
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar analyze <log or directory>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar mods <game directory>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar mcreator <project directory>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar watch <game directory>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar version
```

- Running `analyze` with no path reads `logs/latest.log` and `crash-reports/` in your current directory.
- Handy flags: `--json` for machine-readable output, `--md` for Markdown, `--lang=zh|en` to switch languages, `--game-dir` / `--mods-dir` for custom paths, `--pick` to pull evidence for one specific mod, `--menu` for the interactive menu, and `--quiet` to print just the verdict.
- Colors are controlled with `--color=always|never|auto` and turn off automatically when you redirect output to a file.
- Exit codes: `0` all good, `2` problems found, `64` bad command usage, `70` runtime error.

## Under the Hood and Lessons Learned

If you're just here to fix a modpack, you can totally stop reading here. The rest is for anyone curious about how OBA ticks—and the weird Minecraft/Java traps we ran into along the way.

### How one error line turns into a verdict

Console output, in-game chat, report files, and the popup window all read from the exact same six-step pipeline:

1. **Collect**: A log4j2 appender grabs `ERROR`/`FATAL` lines live, while a watcher keeps an eye on `crash-reports/`.
2. **Index**: Scans `mods/*.jar` to build two lookup maps—exact class name to mod, and package prefix to mod.
3. **Match rules**: Runs 52 regex rules over each line, keeping only the most specific match.
4. **Resolve stack frames**: Looks up every `at` class in the index, falling back to package prefixes if needed. Shared class names get sorted out using jar hints and module metadata.
5. **Score**: Weighs how close a frame is to the root cause, rule confidence, whether the mod ID shows up in the log text, and whether multiple frames agree.
6. **Report**: Builds a headline, culprit card (mod, jar file, first frame, confidence), issue list, and next steps.

### Log collection gotchas

**Why hook a log4j2 appender instead of reading stdout?** Reading stdout means spawning a wrapper process, misses early lines printed before a server redirects output, and loses log levels. An appender sees the real `Level` and logger name before the line even hits disk.

A few traps we learned the hard way:

- **Don't use `level.isInRange(Level.ERROR, Level.ALL)`**: Log4j2 numbers severity backwards (`FATAL=100`, `ERROR=200`, `INFO=400`), so that call actually means "ERROR through most verbose" and flags normal `INFO` lines as errors. OBA uses `isMoreSpecificThan(Level.ERROR)` instead, and only `isMoreSpecificThan(Level.FATAL)` counts as fatal.
- **Never analyze on the appender thread**: One giant log line hitting a backtracking regex can freeze log writing for the whole game. Lines get capped at 4,096 characters, a full rule pass gets a 2-second budget, and everything runs off-thread in a single-worker queue.
- **Don't eat your own output**: Any line starting with `[OBA] ` gets skipped right away so OBA doesn't treat its own reports as new crashes.
- **Keep spam under control**: Identical lines are analyzed at most once every 5 seconds; identical verdicts are announced at most once every 5 minutes, with a repeat count tacked on next time.
- **Crash report safety net**: Any new file in `crash-reports/` (newer than session start) joins the timeline, and a shutdown hook writes a fallback report if the game exits too fast for live analysis.

### Building the mod index

Attribution is only as solid as its index. Each jar gets opened once to grab its `modId`, display name, version, filename, and every `.class` name and package prefix inside. Four things turned out to be must-haves:

- **Don't rely only on the loader's file list**: NeoForge's `IModFileInfo` hands back virtual union-filesystem paths where `Files.isRegularFile` returns `false`. Relying on it alone once indexed only 3 out of 16 mods. So OBA also walks `<game dir>/mods/*.jar` directly and deduplicates by path.
- **Keep platform jars out**: Anything under `libraries/`, or named `neoforge-*`, `forge-*`, `client-extra`, or `securejarhandler`, isn't a mod—leaving them in makes OBA blame the loader itself.
- **Don't slow down startup**: Indexing runs in parallel on a background pool (`min(8, CPU cores)`), and rescans are skipped if `mods/` hasn't changed (same names, sizes, and timestamps).
- **Handle jar-in-jar mods cleanly**: Nested mods often live inside virtual zip filesystems opened via `FileSystems.newFileSystem`, where `Path.toFile()` blows up with `UnsupportedOperationException`. OBA streams every jar through `ModFiles` (`isPlainFile` / `contains` / `readAllBytes`), only touches local paths for real files, and never mounts zip filesystems itself. That way embedded mods count as independent sources and can take the blame on their own.

### Attribution and confidence scoring

A frame lands on a mod either by exact class-name match or a tight package-prefix match. When neither works, OBA admits "no stack frame belongs to a mod" and sticks to the rule's advice—better to stay honest than frame an innocent mod.

**Confidence is a weighted score, not a probability:**

- Each frame starts at `0.30 + 0.10 × depth`, multiplied by the matched rule's confidence.
- Positional bonuses add `+0.85` for the root-cause frame and `+0.35` for other frames in the chain.
- Frames inside library code or weak package-fragment matches get discounted by `0.45`; spotting the mod ID or filename in the log body adds an extra piece of evidence.
- Bands & percentages: `≥ 2.0` is "Very high", `≥ 0.9` is "High", `≥ 0.45` is "Medium", anything lower is "Low". The UI percentage is `score / 2.5` capped at `99%`—since it's accumulated weight rather than a probability, it never claims 100%. Below the lowest band, no culprit is named.

*(The experimental branch adds four more guardrails on top: incident splitting, the `0.55` shared-class discount, exact-match-only first-frame bonuses, and per-frame log line numbers—see [What Changed in 2.2.0Bate](#what-changed-in-220bate).)*

### Keeping false positives out

- **Ignore common library namespaces**: Missing classes in `org.jetbrains.annotations`, `kotlin`, `com.google`, `org.apache`, `io.netty`, or `org.slf4j` are usually just missing `provided` deps and stay quiet—unless the class starts with `net.minecraft.client.`.
- **No platform jars in the index**: Already kept out, so the loader never gets falsely blamed.
- **Shader sampler names aren't mods**: When a shader logs `could not find sampler named Sampler2`, `Sampler2` is just a name the shader made up. OBA notes the missing sampler without trying to pin it on a mod.
- **Don't spam report files for lone warnings**: A warning-level hit with no mod attached prints once to the console and doesn't write a report file, so per-frame graphics warnings won't litter your logs folder.
- **Strip the noise before deduplicating**: Before comparing two lines, OBA strips `Caused by:`, `Exception message:`, and `Suppressed:` prefixes and replaces numbers with placeholders—so the same error at a different coordinate or timestamp doesn't get counted twice.

## All 52 Built-in Rules

OBA ships with **52 ready-to-go regex rules** across 12 categories: loader & dependencies, mod files, Mixin, Access Transformers, class loading, registries & resources, saves & worlds, rendering & shaders, memory & stalls, server/client mismatches, mod lifecycle, and Sinytra Connector. Collapsed below so it doesn't eat half the page:

<details>
<summary>Click to expand all 52 built-in rules</summary>

### Loader and dependencies (6)

| Rule ID | Matches | Verdict |
|---|---|---|
| `neoforge.missing_dependency` | `Missing or unsupported mandatory dependencies` block | Names the missing prerequisite mod |
| `neoforge.missing_dependency_generic` | Same dependency mismatch without the full list | Infers the missing mod from context |
| `neoforge.incompatible_mod` | `Mod ... requires ... which is missing` | Version incompatibility |
| `neoforge.dependency_version` | Unsatisfied range in `requires <mod> <range>` | Installed mod is too old or too new |
| `fml.duplicate_mod` | `Found duplicate mods` | Duplicate `modId`; lists both files |
| `fml.duplicate_mod_alt` | Older FML phrasing for duplicate mods | Same as above |

### Mod files (3)

| Rule ID | Matches | Verdict |
|---|---|---|
| `loader.invalid_mod_file` | `InvalidModFileException` / `Missing required field ... in dependency` / `found an invalid mod file` | One invalid jar blocks the entire `mods/` folder; names the file |
| `jar.corrupt` | `zip END header not found` / `invalid CEN header` | Incomplete or corrupted jar download |
| `jarjar.missing` | `Unable to resolve ... inside jar` | Missing nested dependency inside a jar-in-jar |

### Mixin (6)

| Rule ID | Matches | Verdict |
|---|---|---|
| `mixin.apply_failed` | `Mixin apply failed` / `MixinTransformerError` | Names the mixin, target class, and offending mod |
| `mixin.apply_failed_alt` | Alternate mixin failure wording | Same as above |
| `mixin.transformer_error` | `MixinTransformerError` | Same, via the transformer error path |
| `mixin.config_failed` | `Failed to load mixin config` | Broken mixin configuration file |
| `mixin.crash` | `org.spongepowered.asm.mixin.throwables.MixinException` | Exception thrown from inside a mixin |
| `mixinextras.version` | Unsatisfied `MixinExtras` version | MixinExtras is out of date |

### Access Transformer (3)

| Rule ID | Matches | Verdict |
|---|---|---|
| `at.final_conflicts` | `Invalid AT final conflicts` / `Invalid access transform final state for target ...` | Two mods' ATs set opposite final states (`public+f` vs `public-f`) on the same field |
| `at.missing_file` | `Access transformer file ... provided by mod ... does not exist` | Mod declares an AT file that is missing from its jar |
| `at.merge_failed` | `AccessTransformerList.loadAT` / `Failed to load/merge/apply/read access transformer` | Failed to merge Access Transformers at startup |

### Class loading and linking (4)

| Rule ID | Matches | Verdict |
|---|---|---|
| `class.noclassdef` | `NoClassDefFoundError: <class>` | Names the missing class and attributes by package |
| `class.classnotfound` | `ClassNotFoundException: <class>` | Same, via `ClassNotFoundException` |
| `class.nosuchmethod` | `NoSuchMethodError` | Missing method, usually a version mismatch |
| `class.nosuchfield` | `NoSuchFieldError` | Missing field, usually a version mismatch |

### Registries and resources (4)

| Rule ID | Matches | Verdict |
|---|---|---|
| `registry.missing` | `Unknown registry key` / `Missing registry` | Missing registry entry, usually a data pack or mod |
| `registry.duplicate` | `Duplicate registration` | Two mods claiming the same ID |
| `datapack.load_failed` | `Failed to load datapack` | Data pack failed to parse |
| `resourcepack.load_failed` | `Failed to load resource pack` | Resource pack failed to parse |

### Saves and worlds (6)

| Rule ID | Matches | Verdict |
|---|---|---|
| `world.ticking_entity` | `Ticking entity` / `Exception while ticking entity` | Broken entity in the save, with type and coordinates |
| `world.ticking_block_entity` | `Ticking block entity` | Broken block entity (chest, machine, spawner) |
| `world.chunk` | `Region file ... is corrupt/missing` / `has truncated header` / `has an invalid sector` / `Failed to load chunk` | Corrupted chunk or region file |
| `world.dataversion` | `Data version ... is newer` / `Unknown data version` | World comes from a newer Minecraft version |
| `world.entity_data` | `Failed to load entity data` / `Invalid entity NBT` | Invalid entity or container NBT |
| `world.level_load` | `Failed to load level data or datapacks` | World failed to load; points at referenced packs or mods |

### Rendering and graphics (10)

| Rule ID | Matches | Verdict |
|---|---|---|
| `opengl.unsupported` | `Unsupported OpenGL version` or version below 3.2 | Outdated GPU driver |
| `graphics.unsupported_driver` | `GLFW error 65542` (Microsoft Basic Render) | No GPU driver installed; falling back to software rendering |
| `graphics.glfw_init` | `Failed to initialize GLFW` | Unable to create window or GL context |
| `graphics.context_lost` | `GL context lost` / `Context lost` | GPU driver dropped the OpenGL context |
| `graphics.shader_compile` | `Shader compile error` / `Could not compile shader` | Names which shader failed to compile |
| `graphics.shader_pack` | `Failed to load shader pack` | Shader pack failed to load |
| `graphics.sampler_missing` | `could not find sampler named` | Missing shader sampler; points to graphics mod or shader pack |
| `graphics.framebuffer` | `Framebuffer is not complete` | Incomplete framebuffer, typically shader-related |
| `graphics.mixin_conflict` | `Mixin conflict` / `already transformed` | Two optimization mods patching the same method |
| `graphics.family_conflict` | Alternate wording for graphics mod family conflicts | Same as above |

### Memory and stalls (2)

| Rule ID | Matches | Verdict |
|---|---|---|
| `memory.outofmemory` | `java.lang.OutOfMemoryError` | Out of heap memory; shows current cap and advice |
| `watchdog.timeout` | Server tick exceeds threshold (timed directly by OBA) | Reports stalled phase and last recorded action |

### Server and client (2)

| Rule ID | Matches | Verdict |
|---|---|---|
| `server.client_class` | `NoClassDefFoundError: net.minecraft.client.*` / `Attempted to load class net/minecraft/client/... for invalid dist DEDICATED_SERVER` | Client-only mod installed on a dedicated server; names class owner |
| `server.client_class_notfound` | `ClassNotFoundException: net.minecraft.client.*` | Same, via `ClassNotFoundException` |

### Mod lifecycle (3)

| Rule ID | Matches | Verdict |
|---|---|---|
| `mod.loading_failed` | `Mod Loading has failed` / `Failed to create mod instance` | Loading phase failed; identifies culprit from context |
| `mod.construct_error` | `Failed to complete lifecycle event CONSTRUCT` | A mod constructor threw an exception |
| `manual.debug_crash` | `Manually triggered debug crash` | Not a bug; triggered manually (e.g. `F3+C`) |

### Sinytra Connector (3)

| Rule ID | Matches | Verdict |
|---|---|---|
| `connector.intermediary` | Intermediary symbols like `class_1234` / `method_5678` / `field_9012` | Fabric mod failed remapping under Connector; names the Fabric mod |
| `connector.failure` | Connector's own errors | Connector version or compatibility issue |
| `connector.missing_mod` | `Requires ... Fabric API` and similar | Missing Fabric-side prerequisite |

</details>

## Multi-Version Support and Startup Order

### How tracks are split

We don't split tracks on every minor patch—we split them whenever the same engine build stops compiling cleanly or behaving the same at runtime. Forge changed mappings and reobf between 1.20.1 and 1.20.2; NeoForge reworked tick events and moved its descriptor around 1.20.5; and by 26.x, both the JDK and build plugins changed.

**Compile-time differences:**

| Track | Target | Build plugin | Notes |
|---|---|---|---|
| 1.20.1 Forge | Forge 47 line | ForgeGradle 6 | Needs reobf |
| 1.20.2–1.20.4 | Forge 48/49, NeoForge 20.2–20.4 | ForgeGradle 6 / NeoGradle userdev | Reobf on Forge only |
| 1.20.5–1.20.6 | Forge 50, NeoForge 20.5–20.6 | Same as above | Forge drops reobf; descriptor moves |
| 1.21.1 | Forge 52, NeoForge 21.1 | Same as above | |
| 26.x (incl. 26.2) | Forge 64–66, NeoForge 26.1.2–26.3 | ForgeGradle 7 / ModDevGradle 2 | Java 25; ForgeGradle 7 rewrote its DSL |

**Runtime reflection checks (instead of hardcoded constants):**

- **Tick events**: Tries `Class.forName` on `event.tick.ServerTickEvent$Post` (new) then `event.TickEvent$ServerTickEvent` (old), registering through `IEventBus.addListener(Class, Consumer)` so nothing ever gets attached to the abstract `Event` class (which throws `IllegalArgumentException`).
- **Mod descriptors**: Three templates in the repo—`mods-forge.toml` (packaged as `mods.toml`) for Forge, and `mods.toml` or `neoforge.mods.toml` for NeoForge—picked automatically per track at build time.
- **Client vs. server check**: Reads only `FMLEnvironment.dist` or the loader marker in `META-INF`. OBA **never** calls `Class.forName("net.minecraft.client.Minecraft")`—on a dedicated server that trips `RuntimeDistCleaner`, and OBA would end up catching its own error and accusing itself of being a client-only mod on a server.

### Getting in early (without deadlocking)

The log collector has to attach before other mods' constructors blow up, otherwise those early crashes slip right past it. This build does three things here:

1. Mod descriptors declare `ordering="BEFORE"` on the loader and `minecraft` dependencies. FML only adds sort edges for `BEFORE`/`AFTER` (the old `NONE` basically threw that vote away). It's still best-effort since NeoForge 21.x+ builds mods in parallel.
2. `lifecycle.start()` was moved right after `EarlyLanguage` and before client font setup, and both the indexing and analysis threads get bumped up two notches (`NORM_PRIORITY + 2`).
3. Startup callbacks no longer trigger lazy class loading: `SeenLine`, `LineWindow.Entry`, and the two scheduling lambdas are warmed up before the appender attaches. Otherwise a log4j callback thread holding `seenLock` could trigger a class load while another mod-loading thread holds the Mixin transformer lock—which literally deadlocked live 26.2 clients.

## Testing and Building

### Regression tests

`ObaRegression.java` in the repo root packs 13 real-world crash test cases and runs as a single file:

```bash
java -cp oba-mc1.21.1-neoforge-2.2.1Bate.jar ObaRegression.java examples
```

It reads samples from `examples/`, writes temp test files to the system temp folder, and exits with `1` if anything fails. Covers dual collection, incident splitting, shared class names, stale crash reports, and manual crashes (doesn't cover live game launches, GUI, or per-version compatibility).

### Building it yourself

```bash
cd versions/1.21.1-neoforge && ./gradlew jar   # Build one track (jar lands in build/libs/)
pwsh tools/build-all.ps1                       # Build all 13 tracks into dist/
pwsh tools/build-all.ps1 -Only 26.2-neoforge   # Build just one specific track
```

- `build-all.ps1` checks every track's real exit code and freshly built jars—if any track fails, the whole run fails. It defaults to `--offline`; pass `-Online` when you need to fetch new dependencies. Only tracks marked as mirrored load `mirror.init.gradle`.
- **JDKs you'll need**: JDK 17 (1.20.1 and Forge 1.20.2–1.20.4), JDK 21 (NeoForge 1.20.5+, Forge 1.20.5+, and the Gradle daemon for 26.2-NeoForge), and JDK 25 (26.x Forge and NeoForge 26.1.2/26.3).
- Your first build pulls dependencies from `maven.neoforged.net` and `maven.minecraftforge.net`. Behind a proxy? Add `systemProp.https.proxyHost` and `systemProp.https.proxyPort` to `gradle.properties`.

## Where Everything Lives

```text
engine/main/java/dev/oba/
├── core/       rules, attribution, reports, text strings
├── mod/        in-game commands, chat reflow, collector, companion launcher
├── cli/        command-line entry point
├── companion/  post-crash popup window (second JVM from the same jar)
└── loader/     loader-agnostic interfaces
src/loader/{forge,neoforge,forge262}/  per-track adapters
versions/<track>/                       self-contained build folder per track
ObaRegression.java                      real-case regression checks (repo root)
```

## Things It Can't Do Yet

- **Super-early crashes**: If Minecraft crashes before OBA is even constructed (like during mod discovery or early dependency checks), there's no popup or report right away—the next launch will catch up from `crash-reports/`.
- **Vanilla-only stack traces**: Attribution needs frames or rules to go on. If a logic bug throws an NPE whose frames all sit inside vanilla Minecraft code, OBA can only give general tips instead of pointing at a mod.
- **Watchdog needs tick events**: If neither `ServerTickEvent$Post` nor `TickEvent$ServerTickEvent` can be found, OBA logs a warning and disables hang detection while everything else keeps working (all 13 tracks find one right now).
- **Startup order is best-effort**: `ordering="BEFORE"` only guides FML's topological sort, and NeoForge 21.x+ constructs mods in parallel. A mod that declares no dependencies at all might still load before OBA.
- **NeoForge 26.2 server startup spam**: NeoForge 26.2 dedicated servers log their own appender errors on startup (Netty missing native `kqueue`/`epoll` libs). OBA won't mistake them for a crash, though they'll still show up in the log.

## Thanks

- Huge thanks to [XinKo_TS](https://space.bilibili.com/1555260755?), QiuLuo (`秋落fluff`), and ChengNan (`城南成南`) for supporting and maintaining this mod
- [McreatorDetector-1192](https://github.com/yiyuyan/McreatorDetector-1192) — Reference ideas for MCreator detection
- [Sinytra Connector](https://github.com/Sinytra/Connector) — Bridging Fabric mods onto NeoForge
- [NeoForged](https://neoforged.net/) and [MinecraftForge](https://github.com/MinecraftForge) — Loaders and event systems
- Everyone who sent in real modpacks and crash logs to help test, Special thanks to: [爱睡觉的白洲梓](https://center.mcmod.cn/1203310/)
- DeepSeek for helping with multi-language translations

## License

[GPL-3.0-only](LICENSE)

---

> **Note:** This English README is translated from the Chinese version. If there is any discrepancy between the two, the [Chinese README](README.md) takes precedence.
