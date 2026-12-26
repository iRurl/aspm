---
title: "使用 Early Light 扫描"
description: "使用 DefectDojo 开源的 Early Light 扫描器发现新披露的漏洞，然后导入扫描结果"
weight: 5
---

[Early Light](https://github.com/DefectDojo/earlylight) 是 DefectDojo 提供的免费开源扫描器，用于发现新出现的漏洞。它覆盖的每一项新披露漏洞都对应一个检测器，全部集成在单个 `earlylight` 二进制文件中。检测器直接从文件本身求证其判定结论，例如编译进库的错误表、Linux 发行版厂商的回溯移植（backport）数据或证书的密钥，而不是轻信版本号字符串。

Early Light 以单个静态二进制文件形式运行在 Linux、macOS 和 Windows 上。它在您自己的机器或 CI 运行器上执行，没有遥测或账号，也不会向 DefectDojo 发送任何数据。您可以像导入其他扫描结果一样，将它的报告导入 DefectDojo Pro 或开源版。

## 检测器

随着漏洞被披露，新版本会不断加入新的检测器。运行 `earlylight detectors` 可列出您当前版本包含的检测器。在 v0.6.0 中共有六个：

| 检测器 | 检测对象 | 扫描模式 |
| --- | --- | --- |
| `brotli` | 存在 CVE-2026-111497（"Node2Shell"）漏洞的 Brotli 解码器：系统 `libbrotlidec`，以及捆绑进 Node.js、.NET、Bun、Electron、Envoy、Python wheel 等软件的副本，外加源码树中固定的 Node.js、.NET 和 Bun 版本 | `fs`、`image`、`repo`、`fix` |
| `emudhra` | 对 2026 年 10 月泄露的 eMudhra 中间 CA 密钥的信任：仍然信任这些密钥的信任库、证书包、密钥库和二进制文件，在未启用 Go 阻止列表（blocklist）的情况下构建的 Go 二进制文件（CVE-2026-111943），以及提供由这些密钥签发证书的服务端 | `fs`、`image`、`host` |
| `java4shell` | 存在 CVE-2026-114938（"Java4Shell"）漏洞的 Java 运行时，即 x86-64 上 HotSpot 的 AVX-512 Base64 解码器中的越界写入问题，已在 OpenJDK 17.0.21.1、21.0.13.1、25.0.5.1 和 27.0.1.1 中修复。它通过虚拟机库来识别 JDK、JRE 以及捆绑在产品中的运行时，并依据编译进其中的版本和代码逐一判定。在源码树中，它会检查 Java 镜像标签、Java 版本和工具链固定版本，以及 Dockerfile 安装的 OpenJDK 软件包。用于关闭该解码器的 JVM 选项会被记录为缓解措施，但该发现项仍标记为存在漏洞 | `fs`、`image`、`repo`、`fix` |
| `nginxh2` | nginx、OpenResty、Tengine、Angie 和 NGINX Plus 中的 nginx HTTP/2 双漏洞 CVE-2026-123007 与 CVE-2026-123633，已在 nginx 1.31.9 和 1.30.7 中修复。它会对每个二进制文件分别判定这两个 CVE，未编译 HTTP/2 的构建不受影响。它会读取二进制文件加载的配置，并报告 HTTP/2 是否已开启。在源码树中，它会检查 nginx 镜像标签、Dockerfile 安装的 nginx 软件包以及配置文件 | `fs`、`image`、`repo`、`fix` |
| `php2shell` | 存在 CVE-2026-109618 和 CVE-2026-109619（"PHP2Shell"）漏洞的 PHP 运行时。由软件包管理器安装的 PHP 会依据其厂商的回溯移植（backport）数据进行判定，而非依据它自报的版本号 | `fs`、`image`、`repo`、`fix` |
| `sshole` | musl libc 上 OpenSSH 的密码认证绕过漏洞（"\*sshole"），已在 OpenSSH 10.6p2 以及 2026 年 11 月 5 日的 Alpine openssh 软件包中修复。它检查每个 sshd 的 C 库、发行版本和软件包数据库，再判断其 `sshd_config` 和账户文件是否使该绕过可达，并报告相关账户。该漏洞目前尚无 CVE 编号 | `fs`、`image`、`host`、`repo`、`fix` |

每个版本还会发布 `detectors.json`（即 `earlylight detectors --format json` 的输出），其中列出每个检测器的 CVE、安全公告、扫描模式以及发现项类型。

## 安装

在 Linux 和 macOS 上，可使用以下任一方式：

```bash
v=v0.6.0   # a release from https://github.com/DefectDojo/earlylight/releases
curl -fsSL "https://raw.githubusercontent.com/DefectDojo/earlylight/$v/install.sh" | EARLYLIGHT_VERSION=$v sh
brew install defectdojo/tap/earlylight
go install github.com/DefectDojo/earlylight/cmd/earlylight@$v
```

这些命令指定的是发布标签，而不是每次合并都会变化的 `main` 分支。

`install.sh` 会依据该版本的 `checksums.txt` 校验二进制文件，并在安装了 `cosign` 时验证该文件的 Sigstore 签名。它默认安装到 `/usr/local/bin`；若该目录不可写，则安装到 `~/.local/bin`。`EARLYLIGHT_VERSION` 用于指定版本；不设置时，`install.sh` 会安装最新版本。可通过设置 `EARLYLIGHT_BIN_DIR` 来指定安装目录。

在 Windows 上，可从[发布页面](https://github.com/DefectDojo/earlylight/releases)下载适用于您体系结构的 `earlylight`（该页面提供各平台的二进制文件），或使用 `go install`。

使用 `earlylight version` 检查安装是否成功。

此外还提供容器镜像，适用于在容器中执行每个步骤的 CI 系统以及 Kubernetes 作业。不使用 `--output` 时，报告会写入标准输出，因此请将其重定向到文件：

```bash
docker run --rm ghcr.io/defectdojo/earlylight:v0.6.0 \
  scan image --format json php:8.3-fpm > earlylight.json
```

该镜像以非 root 用户运行。如果改为使用 `--output` 将报告写入挂载目录，还需同时传入 `--user "$(id -u)"`，使其具备写入权限。

## 执行扫描

```bash
earlylight scan <mode> [flags] TARGET...
```

| 模式 | 扫描目标 | 示例 |
| --- | --- | --- |
| `fs` | 本机上的目录或文件。使用 `/` 表示整个系统 | `sudo earlylight scan fs /` |
| `image` | 容器镜像，会从其镜像仓库拉取 | `earlylight scan image php:8.3-fpm node:24-slim` |
| `repo` | 源码树：其 Dockerfile、Compose 文件、Kubernetes 清单、Helm values 和 CI 文件所构建与部署的镜像，以及它固定的运行时和软件包 | `earlylight scan repo .` |
| `host` | 在线服务器：`emudhra` 使用 TLS，`sshole` 使用 SSH（`host`、`host:port` 或 URL） | `earlylight scan host example.com` |

对于源码树，请使用 `repo` 而非 `fs`。`fs` 只读取已安装的软件，不会检查源码树中的镜像引用和版本固定（pin），因此会把锁定了存在漏洞版本的仓库报告为干净。

支持该模式的每个检测器都会运行，除非您通过 `--detector` 指定部分检测器，例如 `--detector brotli,php2shell`。

**请将参数选项放在目标之前。** 第一个目标之后的所有内容都会被当作另一个目标，因此 `earlylight scan image node:24-slim --format json` 会尝试扫描名为 `node:24-slim`、`--format` 和 `json` 的镜像，且不会写出 JSON 报告。

常用选项：

- `--format text|json|sarif` 与 `--output FILE`：报告格式及输出位置。DefectDojo 可导入 `json` 和 `sarif`。
- `--exit-zero`：即使存在易受攻击的对象也以 0 退出，适用于导入报告而非让步骤失败的流水线。出错时仍以 2 退出。
- `--platform OS/ARCH|all`：扫描多平台镜像中的哪个平台。默认值为 `linux/amd64`。
- `--show-cleared`：同时列出 Early Light 已证实修复或未在使用的发现项。
- `--public-registries-only`：用于对不受您控制的代码（例如来自 fork 的拉取请求）执行 `repo` 扫描。启用后，Early Light 仅访问公开镜像仓库。

### 扫描镜像

`scan image` 会直接从镜像仓库下载镜像，不经过本地 Docker 守护进程。它使用 `docker login` 保存的凭据，因此在扫描私有镜像前，或因 Docker Hub 的匿名拉取限额导致扫描以 `TOOMANYREQUESTS` 中止时，请先登录。

要扫描仅存在于本机的镜像，请先将其保存为文件：

```bash
docker save -o app.tar myorg/app:dev
earlylight scan image docker-archive:app.tar
```

### 修复源码树

对于扫描模式中包含 `fix` 的检测器，`earlylight fix` 会将 `repo` 扫描发现的版本固定和镜像引用更新为已修复的版本。使用 `--dry-run` 可预览更改，它会打印每项更改及其差异：

```bash
earlylight fix --dry-run .
```

```text
would fix  .nvmrc:1  Changes Node.js 24.10.0 to 24.22.1 on line 1 of .nvmrc, the fixed release of the same line for CVE-2026-111497 (the bundled Brotli decoder).
           @@ .nvmrc line 1 @@
           - 24.10.0
           + 24.22.1
```

当 `fix` 能够修改所有存在漏洞的发现项时以 0 退出，有部分需要手动修复时以 1 退出，出错时以 2 退出。某些检测器会自行输出一行汇总，因此在其他检测器提出的更改之后，可能会出现一行 `nothing to change`。

## 判定结论与退出状态

Early Light 为每个发现项给出五种判定结论之一。只有在有明确理由时，发现项才会被排除（`fixed`、`inactive` 或 `managed`）；当检测器无法给出理由时，判定为 `unknown`。

| 判定结论 | 含义 | 是否导入 DefectDojo |
| --- | --- | --- |
| `vulnerable` | 已证实暴露于漏洞 | 是 |
| `unknown` | 证据不足以定论。理由中说明了需要核查的内容 | 是 |
| `fixed` | 已证实包含修复 | 否 |
| `inactive` | 存在，但经证实未被使用 | 否 |
| `managed` | 由其他防护层决定，例如操作系统钥匙串或浏览器的阻止列表 | 否 |

退出状态如下：

- `1`：存在易受攻击的对象，即使另一个目标扫描失败也是如此
- `2`：出错时（例如某个目标无法扫描）且没有其他易受攻击对象。使用 `--exit-zero` 时，出错始终以 2 退出
- `3`：没有易受攻击的对象，但存在 `unknown` 结论
- `0`：其他情况

扫描失败的目标（例如镜像仓库拒绝提供的镜像）仍会列在报告中，并在 JSON 中带有 `error` 字段。由于退出状态 1 可能掩盖失败的目标，请检查每个目标的 `error` 字段，以免将空的或不完整的测试误认为干净的结果。

## 导入 DefectDojo

Early Light 可输出两种 DefectDojo 能够导入的报告格式：

|  | JSON（`--format json`） | SARIF（`--format sarif`） |
| --- | --- | --- |
| 扫描类型 | **Early Light Scan** | **SARIF** |
| 标题 | `<detector>/<kind>: <message>` | 消息与理由 |
| `unknown` 发现项 | 标记 `needs-review`，理由位于描述开头 | 不标记。标题以 `Could not be settled:` 开头，严重程度取该类型的评分，因此大多数导入为严重 |
| 组件名称与版本 | 当发现项指明时设置，例如 `php` `8.3.0` 或 `node` `24.10.0` | 不设置 |
| CVE | 仅包含发现项自身的 CVE。eMudhra 信任库发现项没有 CVE | 每个发现项都会获得其检测器的 CVE |
| 重新导入时的匹配 | 按检测器、类型、目标和路径匹配，因此在例如已安装版本发生变化时，发现项仍是同一个发现项 | 按 Early Light 报告的所有事实匹配，包括版本号，因此版本变化会关闭该发现项并新开一个发现项 |

请使用 JSON 搭配 **Early Light Scan** 类型，DefectDojo 开源版从 3.5.103 起提供该类型。如果版本更早，或**扫描类型**列表中未列出 **Early Light Scan**，请使用 SARIF。[Early Light 解析器](/supported_tools/parsers/file/earlylight/)页面说明了各 JSON 字段的映射方式以及严重程度的确定规则。

### 从界面导入

1. 运行扫描并生成 JSON 报告：

    ```bash
    earlylight scan image --format json --output earlylight.json php:8.3-fpm
    ```

2. 打开用于存放结果的测试活动并导入扫描。参见[导入扫描表单](/import_data/import_scan_files/os__import_scan_ui/)（开源版）或[导入扫描表单](/import_data/import_scan_files/pro__import_scan_ui/)（Pro 版）。
3. 将**扫描类型**设为 **Early Light Scan**，选择 `earlylight.json` 并提交。

覆盖多个目标的报告（例如一次命令扫描多个镜像）会导入为一个测试，其中包含所有目标的发现项。若报告中没有 `vulnerable` 或 `unknown` 的发现项，则会创建一个空的测试。

### 从 API 导入

使用 `/api/v2/reimport-scan/` 端点，使每次运行都更新同一个测试：

```bash
earlylight scan image --exit-zero --format json --output earlylight.json myorg/app:prod

curl -X POST "https://defectdojo.example.com/api/v2/reimport-scan/" \
  -H "Authorization: Token $DEFECTDOJO_API_TOKEN" \
  -F "file=@earlylight.json" \
  -F "scan_type=Early Light Scan" \
  -F "product_type_name=Platform" \
  -F "product_name=app" \
  -F "engagement_name=Early Light" \
  -F "test_title=myorg/app:prod" \
  -F "auto_create_context=true"
```

`product_type_name` 和 `product_name` 分别对应组织（产品类型）和资产（产品）。启用 `auto_create_context` 后，尚不存在的对象会自动创建。

每次重新导入时，仍被报告的发现项保持原样，新报告中缺失的发现项会被关闭，而已关闭又再次被报告的发现项会被重新打开。请为每个镜像或源码树指定各自的 `test_title`，以免一个目标的扫描关闭另一个目标的发现项。其他参数请参阅[通过 API 导入](/import_data/import_scan_files/api_pipeline_modelling/)。

## 在 GitHub Actions 中运行 Early Light

安装 Early Light，生成 JSON 报告，并使用 [DefectDojo Action](/import_data/import_scan_files/github_actions/) 导入：

```yaml
name: Early Light
on:
  push:
    branches: [main]
  schedule:
    - cron: "0 6 * * *"

permissions:
  contents: read

jobs:
  earlylight:
    runs-on: ubuntu-latest
    env:
      EARLYLIGHT_VERSION: v0.6.0
      EARLYLIGHT_BIN_DIR: ${{ runner.temp }}/earlylight
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - name: Scan
        run: |
          curl -fsSL "https://raw.githubusercontent.com/DefectDojo/earlylight/$EARLYLIGHT_VERSION/install.sh" | sh
          "$EARLYLIGHT_BIN_DIR/earlylight" scan repo --exit-zero --format json --output earlylight.json .
      - name: Import into DefectDojo
        uses: DefectDojo/defectdojo-action@v1
        with:
          defectdojo-url: https://defectdojo.example.com
          api-token: ${{ secrets.DEFECTDOJO_API_TOKEN }}
          file: earlylight.json
          scan-type: Early Light Scan
          test-title: Early Light
          fail-on: critical
```

`--exit-zero` 使存在易受攻击对象时仍能执行导入，随后由 DefectDojo Action 的 `fail-on` 决定作业是否失败。扫描出错时仍会以 2 退出并中止作业。

该工作流将 Early Light 固定在某一个版本，因此只有在您更改 `EARLYLIGHT_VERSION` 时才会获得新的检测器。若要在新检测器发布后立即使用它们，请移除 `EARLYLIGHT_VERSION` 并从 `main` 安装；这样定时运行每天都会使用最新版本，但代价是执行未经您审阅的代码。

除非设置了 `engagement-name`，否则 DefectDojo Action 会将结果放入以分支命名的测试活动中。参见[发现项的去向](/import_data/import_scan_files/github_actions/#where-the-findings-go)。

### 使用 Early Light Action

[Early Light Action](https://github.com/marketplace/actions/early-light-by-defectdojo) 会安装经过校验和验证的发布版本，生成 SARIF 报告，并在作业摘要中添加发现项表格。配合 `upload-sarif: true` 与 `security-events: write` 权限，它还会将报告上传到 GitHub 代码扫描。

要导入其报告，请使用 **SARIF** 扫描类型，并设置 `fail-on: never`，以免存在漏洞的结果在导入前就中止作业。请为该测试指定单独的 `test-title`：否则其名称将为 `SARIF`，重新导入会关闭导入到同一测试活动中的其他 SARIF 报告的发现项。

```yaml
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - uses: DefectDojo/earlylight@v0.6.0
        with:
          mode: repo            # fs, image, repo or host
          target: .
          fail-on: never
      - uses: DefectDojo/defectdojo-action@v1
        with:
          defectdojo-url: https://defectdojo.example.com
          api-token: ${{ secrets.DEFECTDOJO_API_TOKEN }}
          file: earlylight.sarif
          scan-type: SARIF
          test-title: Early Light
          fail-on: critical
```

如上所示，请将该 Action 固定在某个发布标签上，切勿固定在分支上。`@v0` 同样可用，但会随每个新的 v0 版本移动。该 Action 会安装其固定到的发布版本。Early Light Action 可在 Linux 和 macOS 运行器上运行。

## 从 AI 智能体运行 Early Light

能够执行 shell 命令的 AI 编程智能体（例如 Claude Code）可以运行 Early Light 并解释结果。将以下提示词粘贴给智能体，并把尖括号中的文本替换为要扫描的目标：

```text
Use Early Light (https://github.com/DefectDojo/earlylight) to check
<this repository | the image myorg/app:prod | this machine> for emerging
vulnerabilities.

1. Run `earlylight version`. If it isn't installed, ask me before
   installing it. On Linux or macOS, find the latest release tag at
   https://github.com/DefectDojo/earlylight/releases/latest and install
   it with:
   v=<release tag>
   curl -fsSL \
     "https://raw.githubusercontent.com/DefectDojo/earlylight/$v/install.sh" \
     | EARLYLIGHT_VERSION=$v sh
   Otherwise, point me to
   https://github.com/DefectDojo/earlylight/releases and stop.
2. Run `earlylight detectors` to see which vulnerabilities this release
   covers. Not every detector runs in every scan mode; the report's
   `detectors` list shows which ones ran.
3. Choose the scan mode:
   - `repo` for a source tree or checked-out repository. It checks the
     images its Dockerfiles, Compose files, Kubernetes manifests, Helm
     values and CI files use, and runtime pins such as `.nvmrc`. Don't
     use `fs` on a source tree: it doesn't check image references or
     pins, so it can report a vulnerable repository as clean.
   - `image` for container images. Images are scanned as linux/amd64;
     add `--platform all` if I deploy other platforms.
   - `fs` for an installed system or a directory of installed software.
     Ask me before using sudo.
   - `host` for a live server. Scan only hosts I have named.
4. Scan with a JSON report, written outside the directory you scan. Put
   every flag before the targets, because anything after the first
   target is read as another target:
   earlylight scan <mode> --format json --output <report path> <target>
   Exit status 1 means something is vulnerable (unknown findings may
   also be present), 3 that nothing is vulnerable but something is
   unknown, and 2 an error. Exit 1 and 3 are results, not a failed
   command.
5. Read the report. For each entry in `targets`, check for an `error`
   field first: a target with one was not scanned, so report it as not
   scanned, never as clean. Also report the count of its `skipped`
   files, and whether they look like files that matter. If an image
   fails with TOOMANYREQUESTS or an authentication error, ask me to run
   `docker login`.
6. Report every finding whose `verdict` is `vulnerable` or `unknown`,
   with its `detector`, `kind`, `path` (and `line` when present),
   `reason` and `fix`. When a finding has no `reason`, use its
   `message`. When it has no `fix`, say the report gives none rather
   than inventing one. For `unknown`, the reason says what evidence is
   missing: check it if you can, and tell me what you found. The same
   issue can appear at several paths, such as a certificate in a bundle
   and in its source file, so group related findings.
7. For a source tree, run `earlylight fix --dry-run <dir>` and show me
   the proposed changes. It exits 0 when it can change every vulnerable
   finding and 1 when some have to be fixed by hand, so list those
   separately. A "nothing to change" line comes from one detector and
   doesn't cancel the changes others propose. Don't run `earlylight fix`
   without `--dry-run` until I agree.
8. Finish with a summary: what was scanned, what is vulnerable, what is
   unknown and what to check next, and what could not be scanned.

Don't upload the report anywhere unless I ask. If I ask you to import it
into DefectDojo, use the /api/v2/reimport-scan/ endpoint with scan_type
"Early Light Scan", read the API token from the DEFECTDOJO_API_TOKEN
environment variable, and never print the token.
```

该提示词将智能体限定在本页所列的命令范围内：安装软件、使用 `sudo`、修改文件或上传报告前都会先征求您的同意，并且只扫描您指定的主机，因为 `host` 扫描会主动连接这些主机。

## 网络访问

Early Light 仅在扫描需要时才会访问网络：

| 命令 | 连接目标 |
| --- | --- |
| `install.sh` 与 Early Light Action | GitHub，用于下载发布版本及其校验和；若安装了 `cosign`，还会访问 Sigstore。固定在 `v0` 或某个提交 SHA 的 Action 还会列出发布标签 |
| `scan image` | 托管各镜像的镜像仓库 |
| `scan repo` 与 `fix` | 托管源码树所引用镜像的镜像仓库。`--offline` 可关闭此访问 |
| `scan host` | 您指定的主机：执行 TLS 握手；对于 `sshole`，还会执行 SSH 握手，询问服务端提供哪些登录方式，且从不发送密码。服务端会将其记录为一次未通过认证的连接 |
| `scan fs` | 无 |

## 链接

- [GitHub 上的 Early Light](https://github.com/DefectDojo/earlylight)
- [发布版本](https://github.com/DefectDojo/earlylight/releases)
- [Early Light 解析器](/supported_tools/parsers/file/earlylight/)
