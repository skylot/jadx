<img src="https://raw.githubusercontent.com/mostafaNazari702/jadx/master/jadx-gui/src/main/resources/logos/jadx-logo.png" width="64" align="left" alt="JADX logo" />

# JADX (fork)

[![Build status](https://img.shields.io/github/actions/workflow/status/mostafaNazari702/jadx/build-test.yml?branch=master)](https://github.com/mostafaNazari702/jadx/actions/workflows/build-test.yml?query=branch%3Amaster)
[![Latest release](https://img.shields.io/github/v/release/mostafaNazari702/jadx?display_name=release)](https://github.com/mostafaNazari702/jadx/releases/latest)
![Java 11+](https://img.shields.io/badge/Java-11%2B-blue)
[![License](https://img.shields.io/github/license/mostafaNazari702/jadx)](LICENSE)

**JADX** is a Dex to Java decompiler. Its command-line and GUI tools produce Java source code from Android Dex and APK files.

This is a fork of [skylot/jadx](https://github.com/skylot/jadx) with its own fixes, features and [releases](#download).

> [!WARNING]
> In most cases JADX can't decompile 100% of the code, so expect some errors.
> See the [troubleshooting guide](https://github.com/skylot/jadx/wiki/Troubleshooting-Q&A#decompilation-issues) for workarounds.

![jadx-gui showing a decompiled class](https://raw.githubusercontent.com/mostafaNazari702/jadx/master/.github/images/jadx-gui.png)

## About this fork

The fork follows the original project, but decides on its own what goes into a release and when:

- **Upstream changes come in one by one.** Version 2.0.0 contains everything in skylot/jadx up to December 27, 2026. Newer changes are reviewed first. The ones left out are listed in the [upstream ledger](https://github.com/mostafaNazari702/jadx/blob/master/.github/upstream-ledger.md) with the reason.
- **Own fixes and features** come on top, starting with the first release after 2.0.0. The [changelog](https://github.com/mostafaNazari702/jadx/blob/master/CHANGELOG.md) lists the changes in each release, both the fork's own and those from upstream.
- **Own version numbers.** Fork releases start at 2.0.0 and use [semantic versioning](https://semver.org). They can't be compared with the version numbers of the original JADX.

## Features

- Decompile Dalvik bytecode to Java from APK, DEX, AAB, APKS, APKM, XAPK and ZIP files
- Decompile Java bytecode (JAR, CLASS, AAR) and smali files
- Decode `AndroidManifest.xml` and other resources from `resources.arsc`
- Rename obfuscated classes, methods and fields with the built-in deobfuscator
- Export the result as a Gradle project

The GUI also lets you:

- View decompiled code with syntax highlighting
- Jump to declarations and find usages
- Search the full text of the code
- Debug smali code ([setup guide](https://github.com/skylot/jadx/wiki/Smali-debugger))

For more, see the [GUI features overview](https://github.com/skylot/jadx/wiki/jadx-gui-features-overview) and the [key bindings](https://github.com/skylot/jadx/wiki/JADX-GUI-Key-bindings).

## Download

Get the files from the [latest release](https://github.com/mostafaNazari702/jadx/releases/latest):

| File | System | Includes | Java |
|---|---|---|---|
| `jadx-<version>.zip` | Windows, Linux, macOS | Command line and GUI | Install separately |
| `jadx-gui-<version>.msi` | Windows | GUI, as an installer | Included |
| `jadx-gui-<version>-with-jre-win.zip` | Windows | GUI | Included |
| `jadx-gui-<version>-win.zip` | Windows | GUI | Install separately |
| `jadx-gui-<version>-mac-aarch64.dmg` | macOS (Apple silicon) | GUI | Included |
| `jadx-gui-<version>-mac-x86_64.dmg` | macOS (Intel) | GUI | Included |

Where Java isn't included, install a 64-bit Java 11 or later, for example from [Adoptium](https://adoptium.net/temurin/releases/).

- **`jadx-<version>.zip`**: unpack it and run `jadx` or `jadx-gui` from the `bin` directory. On Windows, use the `.bat` files.
- **Windows ZIP files**: unpack and run `jadx-gui-<version>.exe`.
- **Windows installer**: it replaces the original JADX if that was also installed from an `.msi` file.

The packages for Arch Linux, Homebrew and Flathub contain the original JADX, not this fork.

> [!NOTE]
> The update check and the crash window in jadx-gui still point to the original JADX.
> Don't install updates offered there, they are for the original and not for this fork.
> To hear about new versions of this fork, watch this repository for releases.
> If JADX crashes, please [open the issue here](https://github.com/mostafaNazari702/jadx/issues/new/choose).

## Usage

```bash
jadx -d out app.apk                                       # decompile into the 'out' directory
jadx -r -d out app.apk                                    # code only, without resources
jadx -e -d out app.apk                                    # save as a Gradle project
jadx --deobf -d out app.apk                               # rename obfuscated names
jadx --single-class com.example.Main -d out app.apk       # decompile one class
jadx-gui app.apk                                          # open the file in the GUI
```

The options below also work in jadx-gui when you start it from the command line. They override the settings from the preferences window.

<details>
<summary><b>All options</b></summary>

```
jadx[-gui] [command] [options] <input files> (.apk, .dex, .jar, .class, .smali, .zip, .aar, .arsc, .aab, .xapk, .apkm, .apks, .jadx.kts)
commands (use '<command> --help' for command options):
  plugins	  - manage jadx plugins

options:
  -d, --output-dir                              - output directory
  -ds, --output-dir-src                         - output directory for sources
  -dr, --output-dir-res                         - output directory for resources
  -r, --no-res                                  - do not decode resources
  -s, --no-src                                  - do not decompile source code
  -j, --threads-count                           - processing threads count, default: half of CPU threads
  --single-class                                - decompile a single class, full name, raw or alias
  --single-class-output                         - file or dir for write if decompile a single class
  --output-format                               - can be 'java' or 'json', default: java
  -e, --export-gradle                           - save as gradle project (set '--export-gradle-type' to 'auto')
  --export-gradle-type                          - Gradle project template for export:
                                                   'auto' - detect automatically
                                                   'android-app' - Android Application (apk)
                                                   'android-library' - Android Library (aar)
                                                   'simple-java' - simple Java
  -m, --decompilation-mode                      - code output mode:
                                                   'auto' - trying best options (default)
                                                   'restructure' - restore code structure (normal java code)
                                                   'simple' - simplified instructions (linear, with goto's)
                                                   'fallback' - raw instructions without modifications
  --show-bad-code                               - show inconsistent code (incorrectly decompiled)
  --no-xml-pretty-print                         - do not prettify XML
  --no-imports                                  - disable use of imports, always write entire package name
  --no-debug-info                               - disable debug info parsing and processing
  --add-debug-lines                             - add comments with debug line numbers if available
  --no-inline-anonymous                         - disable anonymous classes inline
  --no-inline-methods                           - disable methods inline
  --no-move-inner-classes                       - disable move inner classes into parent
  --no-inline-kotlin-lambda                     - disable inline for Kotlin lambdas
  --no-finally                                  - don't extract finally block
  --no-restore-switch-over-string               - don't restore switch over string
  --no-replace-consts                           - don't replace constant value with matching constant field
  --escape-unicode                              - escape non latin characters in strings (with \u)
  --respect-bytecode-access-modifiers           - don't change original access modifiers
  --mappings-path                               - deobfuscation mappings file or directory. Allowed formats: Tiny and Tiny v2 (both '.tiny'), Enigma (.mapping) or Enigma directory
  --mappings-mode                               - set mode for handling the deobfuscation mapping file:
                                                   'read' - just read, user can always save manually (default)
                                                   'read-and-autosave-every-change' - read and autosave after every change
                                                   'read-and-autosave-before-closing' - read and autosave before exiting the app or closing the project
                                                   'ignore' - don't read or save (can be used to skip loading mapping files referenced in the project file)
  --deobf                                       - activate deobfuscation
  --deobf-min                                   - min length of name, renamed if shorter, default: 3
  --deobf-max                                   - max length of name, renamed if longer, default: 64
  --deobf-whitelist                             - space separated list of classes (full name) and packages (ends with '.*') to exclude from deobfuscation, default: android.support.v4.* android.support.v7.* android.support.v4.os.* android.support.annotation.Px androidx.core.os.* androidx.annotation.Px
  --deobf-cfg-file                              - deobfuscation mappings file used for JADX auto-generated names (in the JOBF file format), default: same dir and name as input file with '.jobf' extension
  --deobf-cfg-file-mode                         - set mode for handling the JADX auto-generated names' deobfuscation map file:
                                                   'read' - read if found, don't save (default)
                                                   'read-or-save' - read if found, save otherwise (don't overwrite)
                                                   'overwrite' - don't read, always save
                                                   'ignore' - don't read and don't save
  --deobf-res-name-source                       - better name source for resources:
                                                   'auto' - automatically select best name (default)
                                                   'resources' - use resources names
                                                   'code' - use R class fields names
  --use-source-name-as-class-name-alias         - use source name as class name alias:
                                                   'always' - always use source name if it's available
                                                   'if-better' - use source name if it seems better than the current one
                                                   'never' - never use source name, even if it's available
  --source-name-repeat-limit                    - allow using source name if it appears less than a limit number, default: 10
  --use-kotlin-methods-for-var-names            - use kotlin intrinsic methods to rename variables, values: disable, apply, apply-and-hide, default: apply
  --use-headers-for-detect-resource-extensions  - Use headers for detect resource extensions if resource obfuscated
  --rename-flags                                - fix options (comma-separated list of):
                                                   'case' - fix case sensitivity issues (according to --fs-case-sensitive option),
                                                   'valid' - rename java identifiers to make them valid,
                                                   'printable' - remove non-printable chars from identifiers,
                                                  or single 'none' - to disable all renames
                                                  or single 'all' - to enable all (default)
  --integer-format                              - how integers are displayed:
                                                   'auto' - automatically select (default)
                                                   'decimal' - use decimal
                                                   'hexadecimal' - use hexadecimal
  --type-update-limit                           - type update limit count (per one instruction), default: 10
  --fs-case-sensitive                           - treat filesystem as case sensitive, false by default
  --cfg                                         - save methods control flow graph to dot file
  --raw-cfg                                     - save methods control flow graph (use raw instructions)
  -f, --fallback                                - set '--decompilation-mode' to 'fallback' (deprecated)
  --use-dx                                      - use dx/d8 to convert java bytecode
  --comments-level                              - set code comments level, values: error, warn, info, debug, user-only, none, default: info
  --log-level                                   - set log level, values: quiet, progress, error, warn, info, debug, default: progress
  -v, --verbose                                 - verbose output (set --log-level to DEBUG)
  -q, --quiet                                   - turn off output (set --log-level to QUIET)
  --disable-plugins                             - comma separated list of plugin ids to disable
  --config <config-ref>                         - load configuration from file, <config-ref> can be:
                                                   path to '.json' file
                                                   short name - uses file with this name from config directory
                                                   'none' - to disable config loading
  --save-config <config-ref>                    - save current options into configuration file and exit, <config-ref> can be:
                                                   empty - for default config
                                                   path to '.json' file
                                                   short name - file will be saved in config directory
  --print-files                                 - print files and directories used by jadx (config, cache, temp)
  --version                                     - print jadx version
  -h, --help                                    - print this help

Plugin options (-P<name>=<value>):
  call-graph: Export application call graph to JSON or DOT
    - call-graph.format                         - save call graph in specified format, values: [none, json, dot], default: none
    - call-graph.unresolved                     - include unresolved method calls in call graph, values: [yes, no], default: no
    - call-graph.includePackages                - comma-separated package prefixes to include in call graph, default:
    - call-graph.excludePackages                - comma-separated package prefixes to exclude from call graph, default:
    - call-graph.useAlias                       - use deobfuscated/aliased names in call graph export, values: [yes, no], default: no
  dex-input: Load .dex and .apk files
    - dex-input.verify-checksum                 - verify dex file checksum before load, values: [yes, no], default: yes
  java-convert: Convert .class, .jar and .aar files to dex
    - java-convert.mode                         - convert mode, values: [dx, d8, both], default: both
    - java-convert.d8-desugar                   - use desugar in d8, values: [yes, no], default: no
  kotlin-metadata: Use kotlin.Metadata annotation for code generation
    - kotlin-metadata.class-alias               - rename class alias, values: [yes, no], default: yes
    - kotlin-metadata.method-args               - rename function arguments, values: [yes, no], default: yes
    - kotlin-metadata.fields                    - rename fields, values: [yes, no], default: yes
    - kotlin-metadata.companion                 - rename companion object, values: [yes, no], default: yes
    - kotlin-metadata.data-class                - add data class modifier, values: [yes, no], default: yes
    - kotlin-metadata.to-string                 - rename fields using toString, values: [yes, no], default: yes
    - kotlin-metadata.getters                   - rename simple getters to field names, values: [yes, no], default: yes
  kotlin-smap: Use kotlin.SourceDebugExtension annotation for rename class alias
    - kotlin-smap.class-alias-source-dbg        - rename class alias from SourceDebugExtension, values: [yes, no], default: no
  rename-mappings: various mappings support
    - rename-mappings.format                    - mapping format, values: [AUTO, TINY_FILE, TINY_2_FILE, ENIGMA_FILE, ENIGMA_DIR, PROGUARD_FILE, SRG_FILE, XSRG_FILE, JAM_FILE, CSRG_FILE, TSRG_FILE, TSRG_2_FILE, INTELLIJ_MIGRATION_MAP_FILE, RECAF_SIMPLE_FILE, JOBF_FILE], default: AUTO
    - rename-mappings.invert                    - invert mapping on load, values: [yes, no], default: no
  smali-input: Load .smali files
    - smali-input.api-level                     - Android API level, default: 27

Environment variables:
  JADX_DISABLE_XML_SECURITY - set to 'true' to disable all security checks for XML files
  JADX_DISABLE_ZIP_SECURITY - set to 'true' to disable all security checks for zip files
  JADX_DISABLE_ALL_SECURITY_FLAGS - set to 'true' to disable all security flags (xml, string, app package)
  JADX_ZIP_MAX_ENTRIES_COUNT - maximum allowed number of entries in zip files (default: 100 000)
  JADX_ZIP_BOMB_MIN_UNCOMPRESSED_SIZE - min size of zip entry to check compression ratio, in bytes (default: 25 MB)
  JADX_ZIP_BOMB_DETECTION_FACTOR - maximum allowed compression ratio of zip entry (default: 100)
  JADX_CONFIG_DIR - custom config directory, using system by default
  JADX_CACHE_DIR - custom cache directory, using system by default
  JADX_TMP_DIR - custom temp directory, using system by default

Examples:
  jadx -d out classes.dex
  jadx --rename-flags "none" classes.dex
  jadx --rename-flags "valid, printable" classes.dex
  jadx --log-level ERROR app.apk
  jadx -Pdex-input.verify-checksum=no app.apk
```

</details>

## Plugins

Plugins can add input formats, renaming rules and GUI features. In jadx-gui, open **Preferences > Plugins** to install and manage them. On the command line, use the `plugins` command:

```bash
jadx plugins --available                          # list plugins you can install
jadx plugins --install <locationId>               # install a plugin by its ID from that list
jadx plugins --list                               # list installed plugins
```

Plugins can run any code on your computer, so only install the ones you trust.
To write your own, see the [plugins guide](https://github.com/skylot/jadx/wiki/Jadx-plugins-guide).

<details>
<summary><b>All options of the <code>plugins</code> command</b></summary>

```
usage: plugins [options]
options:
  -i, --install <locationId>      - install plugin with locationId
  -j, --install-jar <path-to.jar> - install plugin from jar file
  -l, --list                      - list installed plugins
  -a, --available                 - list available plugins from jadx-plugins-list (aka marketplace)
  -u, --update                    - update installed plugins
  --uninstall <pluginId>          - uninstall plugin with pluginId
  --disable <pluginId>            - disable plugin with pluginId
  --enable <pluginId>             - enable plugin with pluginId
  --list-all                      - list all plugins including bundled and dropins
  --list-versions <locationId>    - fetch latest versions of plugin from locationId (will download all artefacts, limited to 10)
  -y, --yes                       - answer yes to confirmation questions
  -h, --help                      - print this help
```

</details>

## Build from source

You need JDK 17 or later:

```bash
git clone https://github.com/mostafaNazari702/jadx.git
cd jadx
./gradlew dist
```

On Windows, run `.\gradlew.bat dist` instead.

The scripts to run JADX are in `build/jadx/bin`. The same files are packed into `build/jadx-dev.zip`.

## Use as a library

You can use JADX in your own Java projects, see the [library guide](https://github.com/skylot/jadx/wiki/Use-jadx-as-a-library). The artifacts on [Maven Central](https://central.sonatype.com/namespace/io.github.skylot) come from the original JADX and don't contain the changes of this fork.

## Help and contributing

The documentation links on this page lead to the wiki of the original project, because this fork has no wiki of its own.

- **Something doesn't work?** Check the [troubleshooting Q&A](https://github.com/skylot/jadx/wiki/Troubleshooting-Q&A) first.
- **Bugs and ideas:** [open an issue](https://github.com/mostafaNazari702/jadx/issues/new/choose) in this repository. For decompilation problems, read [how to open an issue](https://github.com/mostafaNazari702/jadx/blob/master/CONTRIBUTING.md#open-issue) first.
- **Pull requests:** follow the [pull request rules](https://github.com/mostafaNazari702/jadx/blob/master/CONTRIBUTING.md#pull-request-process) and use a title like `fix(gui): short description`.

## License

JADX was created by [skylot](https://github.com/skylot) and its [contributors](https://github.com/skylot/jadx/graphs/contributors). The original project and this fork are licensed under the [Apache License 2.0](LICENSE). Notices for third-party code are in the [NOTICE](NOTICE) file.
