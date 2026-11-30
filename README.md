# ZeAuto_TFC Rules

[简体中文](#简体中文) · [English](#english)

## 简体中文

ZeAuto_TFC Rules 是由 yyZe 维护的整合规则组件。它适配群峦传说的冶金、食物保鲜和容器规则，并为整合包提供战斗、自然生成与世界进度规则。

构建需要 Python 3.11 或更高版本、JDK 21，以及已完成安装的 Minecraft 1.21.1 / NeoForge 21.1.265 客户端和服务端。两端的 `mods` 目录需要包含 `neoforge.mods.toml` 声明的对应依赖。客户端的库目录需包含 NeoForge 客户端 JAR 和 Minecraft 的 SRG JAR。

在组件目录运行以下命令，并替换安装目录。若 JDK 21 已加入 `PATH`，可以省略 `--javac`。

```sh
python build.py --client-libs client/libraries --client-mods client/mods --server-libs server/libraries --server-mods server/mods --javac javac --output build
```

构建产物为 `build/mc-mod-rules-1.1.0.jar`。将同一份 JAR 放入客户端与服务端的 `mods` 目录。

组件源码采用 GPL-3.0-or-later，全文见 [LICENSE](LICENSE)。44 张源自 TerraFirmaCraft 4.2.16 的贴图保留 [EUPL-1.2](EUPL-1.2.txt)，路径和修改记录见 [第三方声明](THIRD-PARTY-NOTICES.txt)。

## English

ZeAuto_TFC Rules is the integration mod for ZeAuto_TFC, maintained by yyZe. It adapts TerraFirmaCraft metalworking, food freshness, and storage and implements the pack's combat, natural spawning, and world progression rules.

Build with Python 3.11 or later and JDK 21. Use installed Minecraft 1.21.1 / NeoForge 21.1.265 client and server files with the matching dependencies listed in `neoforge.mods.toml`. The client libraries must include NeoForge's client JAR and Minecraft's SRG JAR.

Run from the component directory with your installation paths. You can omit `--javac` when JDK 21 is on `PATH`.

```sh
python build.py --client-libs client/libraries --client-mods client/mods --server-libs server/libraries --server-mods server/mods --javac javac --output build
```

The build writes `build/mc-mod-rules-1.1.0.jar`. Install the same JAR in the client and server `mods` directories.

The component source uses GPL-3.0-or-later. See [LICENSE](LICENSE). Forty-four textures adapted from TerraFirmaCraft 4.2.16 retain [EUPL-1.2](EUPL-1.2.txt). See the [third-party notices](THIRD-PARTY-NOTICES.txt) for paths and modification details.
