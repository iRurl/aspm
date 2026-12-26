---
title: "将不受支持的工具转换为 Generic Findings Import"
# 通过 {{< prompt "generic-findings-converter" >}} 嵌入此提示词的页面。
page: "/supported_tools/parsers/file/generic"
weight: 20
---
如果 DefectDojo 没有针对你所用工具的解析器，AI 助手（如 Claude、ChatGPT 或 Copilot）可以编写一个转换器，将其输出转换为 [Generic Findings Import JSON 格式](/supported_tools/parsers/file/generic/#json-format)。把工具输出样例附在对话中，并提供以下提示词。该提示词列出了最常导致导入失败的格式规则。

另请注意，此场景也可通过 DefectDojo 的 [Universal Parser](/import_data/pro/specialized_import/universal_parser/) 处理。Universal Parser 允许你导入任意 XML、CSV 或 JSON 文件，并将字段映射到发现项字段。

```text
编写一个 [Python 3] 脚本，将所附的 [tool name] 报告转换为
DefectDojo 的 "Generic Findings Import" JSON 格式。该脚本接受一个文件路径参数，
并将转换后的 JSON 写入标准输出。

输出格式，请严格遵守：
- 顶层：{"type": "[ToolName]", "findings": [ ... ]}。
  始终设置 "type"。DefectDojo 会据此将测试类型命名为 "[ToolName] Scan (Generic
  Findings Import)"。缺少 "type" 时，发现项会与该实例上所有其他通用导入混在一起。
- 每个发现项必须包含 "title"、"severity" 和 "description"。
  severity 为 Critical、High、Medium、Low、Info 之一。请将工具自身的级别
  明确映射到这些值。任何其他值都会导致整个导入失败。
- 仅使用以下可选键。任何不在该列表中的键都会导致导入失败，并报
  "Not allowed fields are present"：
    date (YYYY-MM-DD), cwe (integer), cwes (list), cve, vulnerability_ids (list),
    cvssv3 (vector with the "CVSS:3.1/" prefix), mitigation, impact, references,
    file_path, line (integer), component_name, component_version,
    fix_available (bool), fix_version, unique_id_from_tool, vuln_id_from_tool,
    endpoints (list of URL strings), tags (list), static_finding (bool),
    dynamic_finding (bool), active (bool), verified (bool),
    cloud_resource (object: "resource_id" required, plus optional "provider",
    "account_id", "region", "service", "resource_type", "resource_name", "labels")
  误报标志为 "false_p"，而不是 "false_positive"。
- 对于云安全态势工具，请将资源的 ARN、Azure 资源 ID 或 GCP 完整资源名称
  放入 cloud_resource.resource_id，每个资源对应一个发现项。
- 布尔值必须是 JSON 的 true/false，而不是字符串。
- 如果工具为每个问题提供了稳定 ID，请将其放入 "unique_id_from_tool"。
  这是最重要的字段：DefectDojo 用它来跨多次运行识别同一个发现项，
  这样即使行号发生变化，重新导入也不会关闭并重建该发现项。
- 不要凭空编造值。宁可省略某个键，也不要填入占位值。

请在脚本之后列出你无法映射的工具字段，以便我复核。
```

该提示词仅列出了转换器通常需要的键。[发现项字段](/supported_tools/parsers/file/generic/#finding-fields)表列出了完整清单。在将转换器用于真实报告之前，请先导入一小批转换后的输出到一个测试产品中进行验证。
