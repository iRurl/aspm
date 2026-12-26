---
title: "从 CI/CD 流水线重新导入扫描结果"
# 通过 {{< prompt "ci-reimport" >}} 嵌入此提示词的页面。
page: "/import_data/import_intro/reimport"
weight: 10
---
如果你使用 AI 助手（如 Claude、ChatGPT 或 Copilot）编写 CI/CD 任务，请将下面的提示词提供给它。请先填写方括号中的值。该提示词列出了助手常犯错的 API 细节，因此它编写的任务会持续更新同一个测试，而不是每次运行都新建一个测试。

```text
编写一个 [GitHub Actions / GitLab CI / Jenkins / Azure DevOps] 任务，在每次构建
[main] 分支后，将 [Trivy] 的扫描结果发送到 DefectDojo。

关于 DefectDojo API 的事实，请严格遵守：
- 基础 URL：[https://dojo.example.com]。仅使用 /api/v2/ 下的端点。
  切勿使用 /api/vue/ 路径；它们会拒绝 API 令牌。
- 使用请求头 "Authorization: Token <key>" 进行认证。从名为 DD_API_KEY 的
  CI 密钥中读取该 key。切勿打印它。
- 使用 POST /api/v2/reimport-scan/ 并配合 multipart/form-data。不要使用
  /api/v2/import-scan/：import 每次运行都会新建一个测试，导致发现项不断堆积。
  Reimport 会更新同一个测试，并在首次运行时创建它。
- 发送以下字段：
    scan_type           = "[Trivy Scan]"   (DefectDojo 解析器列表中的准确字符串；区分大小写)
    file                = 报告文件
    product_type_name   = "[Engineering]"
    product_name        = "[my-service]"
    engagement_name     = "[CI/CD]"
    test_title          = "[Trivy]"        (每个扫描器对应一个测试)
    auto_create_context = true             (首次运行时创建产品和测试活动)
    branch_tag, commit_hash, build_id      = 来自 CI 环境变量
- 界面可能会把产品称为 "Asset"，把产品类型称为 "Organization"。
  API 仍使用 product_name 和 product_type_name。
- close_old_findings 在 reimport 时已默认设为 true（报告中缺失的发现项会被关闭）。
  除非扫描只覆盖服务的一部分，否则请保持该设置开启。
- 成功状态为 HTTP 201。对于其他任何状态码，请打印响应体并让任务失败。
- 遇到 HTTP 409 时，表示对同一测试的另一次导入仍在进行：等待一分钟并重试一次。
- 客户端超时时，请勿未经检查就直接重试。服务器可能仍在处理第一个请求。

另外单独给出 curl 命令，方便我先在本地测试。
```

在流水线中运行之前，请先检查结果。尤其要确认 `scan_type` 与工具[解析器页面](/supported_tools/parsers/)上的名称一致。
