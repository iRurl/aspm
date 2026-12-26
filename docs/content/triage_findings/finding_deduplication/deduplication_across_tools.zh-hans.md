---
title: DefectDojo 如何跨安全工具对发现项去重
description: DefectDojo 本身不执行扫描。它从 500 多种安全工具导入发现项，进行标准化，并在单一工具内、跨工具以及跨重新导入执行去重，使每个漏洞都以一个活动发现项进入修复流程。
weight: -1
---
DefectDojo 本身不执行任何扫描。它通过报告文件、API 导入和连接器从 500 多种安全工具摄取发现项，将每个结果标准化为统一的发现项格式，然后执行去重：在单一工具内、跨不同工具以及跨同一扫描的重复导入。去重后保留的发现项即为团队需要修复的发现项，并附带 SLA 期限、Jira 及其他工单集成、风险接受，以及当工具不再报告某个发现项时通过重新导入将其关闭。

本页说明匹配的工作原理以及控制它的设置。有关重复项的日常处理视图，请参阅[关于去重](/triage_findings/finding_deduplication/about_deduplication/)。

## 导入时发现项会发生什么

1. 对应工具的解析器读取报告，并将每个结果映射到 DefectDojo 的发现项字段，例如标题、严重程度、CWE、漏洞 ID（CVE、GHSA 等）、组件名称和版本、文件路径和行号、端点，以及工具为结果提供的自有标识符（如有）。
2. DefectDojo 根据该工具配置的字段为每个发现项计算哈希码。
3. 在重新导入到现有测试时，每个传入结果首先与该测试中已有的发现项比对。匹配成功则更新现有发现项而非创建新发现项，工具不再报告的发现项可以被关闭。
4. 随后，每个新创建的发现项会与同一资产中（若测试活动已隔离，则为同一测试活动中）的现有发现项比对。如果匹配，则标记为最早匹配发现项的重复项。
5. 原始发现项保持活动状态，继续进入分诊和修复流程。重复项被设为非活动状态。

必须启用去重，第 4 步才会执行。在社区版中，请在「系统设置」中启用「发现项去重」。在 DefectDojo Pro 中，请参阅[启用去重](/triage_findings/finding_deduplication/pro_enabling_product_deduplication/)。

## 去重算法

每个工具被分配四种算法之一。在社区版中，分配规则位于 `dojo/settings/settings.dist.py` 的 `DEDUPLICATION_ALGORITHM_PER_PARSER` 中，以扫描类型为键，同一算法同时用于去重和重新导入匹配。未配置的工具使用 Legacy。

| 算法 | 设置值 | 比较内容 | 能否跨工具匹配？ |
| --- | --- | --- | --- |
| 哈希码 | `hash_code` | 根据工具配置字段生成的哈希码 | 是，当两个发现项哈希码相同时 |
| 工具唯一 ID | `unique_id_from_tool` | 工具为结果分配的标识符 | 否，仅限同一工具的发现项 |
| 工具唯一 ID 或哈希码 | `unique_id_from_tool_or_hash_code` | 工具标识符（仅限同一工具）或哈希码 | 是，通过哈希码 |
| 传统（Legacy） | `legacy` | 标题相同或 CWE 相同，加上端点匹配（静态发现项则为文件路径和行号相同），再加上哈希码相同 | 是，在相同哈希码条件下 |

对于为每个结果提供永久标识符的工具，「工具唯一 ID」是最稳定的选择，因为即使标题、描述或行号发生变化，匹配仍然有效。它不会跨工具匹配，因为一个工具的标识符对另一个工具没有意义。

对于「哈希码」和「工具唯一 ID 或哈希码」，还会检查端点。当任一发现项具有端点时，双方必须至少有一个端点在 `DEDUPE_ALGO_ENDPOINT_FIELDS` 列出的属性上匹配，该设置默认为主机和路径。空列表会关闭此项检查。「工具唯一 ID」会忽略端点。

## 各工具的哈希码字段

`dojo/settings/settings.dist.py` 中的 `HASHCODE_FIELDS_PER_SCANNER` 按工具列出了参与哈希码计算的发现项字段。以下默认配置展示了不同工具的调优方式：

| 工具 | 默认哈希码字段 |
| --- | --- |
| ZAP Scan | title, cwe, severity |
| Trivy Scan | title, severity, vulnerability_ids, cwe, description |
| Snyk Scan | vuln_id_from_tool, file_path, component_name, component_version |
| Bandit Scan | file_path, line, vuln_id_from_tool |

可用的字段列于 `HASHCODE_ALLOWED_FIELDS`：title、cwe、cwes、vulnerability_ids、line、file_path、payload、component_name、component_version、description、endpoints、unique_id_from_tool、severity、vuln_id_from_tool 和 mitigation。这些值会被拼接、忽略大小写进行比较，并以 SHA-256 进行哈希。`HASH_CODE_FIELDS_ALWAYS` 会将发现项的 `service` 值加入每个哈希，因此 `service` 值不同的两个发现项永远不会通过哈希码匹配。

如果工具没有对应条目，或条目中指定了不允许的字段，DefectDojo 会回退到由标题、CWE、行号、文件路径和描述组成的传统哈希。当某工具的 `HASHCODE_ALLOWS_NULL_CWE` 为 false 时，没有 CWE 的发现项也会采用同样的回退方式。

可以通过 `DD_DEDUPLICATION_ALGORITHM_PER_PARSER` 和 `DD_HASHCODE_FIELDS_PER_SCANNER` 环境变量覆盖每个工具的算法和哈希码字段。现有发现项会保留其旧哈希码，直到运行 `dedupe` 管理命令。[去重调优（开源版）](/triage_findings/finding_deduplication/os__deduplication_tuning/)提供了两者的示例。

在 DefectDojo Pro 中，可在界面「设置 > 发现项工作流 > 匹配配置」中进行相同选择，其中每个工具对同工具、跨工具和重新导入匹配分别设有独立设置。请参阅[去重调优（Pro）](/triage_findings/finding_deduplication/pro__deduplication_tuning/)。

## 同工具与跨工具去重

同工具去重涵盖最常见的情况：同一扫描器在一次又一次扫描中报告同一问题。四种算法均可处理此情况。

跨工具去重涵盖两个不同工具报告同一问题的情况，例如两个依赖扫描器在同一软件包中都标记了同一个 CVE。由于工具自身的标识符只在单一工具内比较，跨工具匹配始终来自哈希码。当两个工具都使用「哈希码」、「工具唯一 ID 或哈希码」或「传统」算法，且两个发现项最终得到相同的哈希码、service 值和端点时，一个工具的发现项就会成为另一个工具发现项的重复项。

在实践中，这意味着要为两个工具配置对相同字段进行哈希，并选择值不依赖于工具的字段。漏洞 ID、CWE、组件名称和版本、文件路径和行号以及端点通常在不同工具间具有相同的值。标题和描述则很少一致，因为每个厂商都有自己的写法。例如，两个 SCA 工具如果对 `vulnerability_ids`、`component_name` 和 `component_version` 进行哈希，只要报告这些值的方式一致，就会对同一软件包版本中的同一 CVE 生成相同的哈希码。如果一个工具还列出了 GHSA ID 而另一个没有，则漏洞 ID 的值不同，哈希码将无法匹配。

发生跨工具匹配时，原始发现项的「发现来源」字段会列出报告过它的所有工具。

DefectDojo Pro 提供了更多跨工具匹配方式。匹配配置中的跨工具设置可以使用与同工具匹配不同的算法和字段列表；「哈希码」算法可以将漏洞 ID 和 CWE 作为集合进行比较；全局组件、全局漏洞 ID 和全局位置算法则可以跨资产匹配。请参阅[去重调优（Pro）](/triage_findings/finding_deduplication/pro__deduplication_tuning/)和[全局组件去重](/triage_findings/finding_deduplication/pro__global_component_deduplication/)。

## 去重范围：资产或测试活动

默认情况下，新发现项会与同一资产（在 API 和旧版本中称为产品）中任意位置的发现项比对。不同资产中的发现项不会相互比对。

要缩小范围，可在某个测试活动上启用「仅在此测试活动内去重」（在 DefectDojo Pro 中该选项为「与其他测试活动的去重隔离」）。当两个测试活动中的任一个启用了此选项时，它们的发现项永远不会相互去重。当一个资产中的测试活动代表不同上下文（例如不同代码仓库），且您希望各自保留自己的发现项时，这很有用。

DefectDojo Pro 还可通过[去重池](/triage_findings/finding_deduplication/pro__dedupe_pools/)扩大范围，将选定的资产分组，使其发现项相互比对去重。

## 重新导入与关闭已修复的发现项

重新导入会将新报告发送到现有测试中，并使用该工具的算法仅将每个传入结果与测试中已有的发现项比对。传统算法在重新导入时按标题和严重程度匹配。

1. 与现有发现项匹配的结果不会创建新发现项。现有发现项保持原位，如果此前已缓解，则会重新激活，除非您设置了「不重新激活」。
2. 没有匹配的结果会成为新发现项，随后按常规流程与资产中的其余发现项进行去重。
3. 如果启用了「关闭旧发现项」，新报告中缺失的测试内发现项将被缓解。在重新导入 API 端点上，`close_old_findings` 默认为 `true`。

常规导入每次都会创建一个新测试。如果设置了 `close_old_findings`，它也可以关闭旧发现项（导入时该选项默认关闭）。随后它会缓解来自同一工具、同一测试活动（或使用 `close_old_findings_product_scope` 时为整个资产）且哈希码或唯一 ID 不在新报告中的活动和已接受风险发现项。两种情况下都只考虑 `service` 值相同的发现项。

完整的重新导入流程请参阅[重新导入](/import_data/import_intro/reimport/)。

## 重复项的显示与关联

标记为重复项的发现项会获得「重复」状态，设为非活动且未验证，并指向其原始发现项。在「查看发现项」页面上，重复项会显示指向原始发现项的「原始」列，以及列出同一原始发现项的其他重复项的「重复项集群」。原始发现项则显示「重复项」列，列出所有标记为它重复项的发现项。

原始发现项始终是最早的匹配发现项，因此较早导入的发现项永远不会变成较新发现项的重复项。匹配链会被展平：如果一个已有重复项的发现项自身变成了重复项，它的重复项会指向新的原始发现项，从而每个重复项都直接链接到同一个原始发现项。

如果匹配的原始发现项已被缓解，而同一漏洞再次以活动发现项出现，DefectDojo 不会将新发现项挂接到已关闭的发现项上。新发现项会作为独立的原始发现项保持活动状态，避免回归漏洞被隐藏。

默认情况下会保留重复项。要限制存储数量，请启用「删除重复发现项」并在系统设置中设置「最大重复数」，详见[关于去重](/triage_findings/finding_deduplication/about_deduplication/#delete-deduplicate-findings)。当自动匹配遗漏了您认为应归为一组的发现项时，可以在[相似发现项](/triage_findings/finding_deduplication/os__similar_findings/)中手动关联它们。

## 从去重到修复

由于重复项处于非活动状态，修复工作在原始发现项上进行。SLA 期限按资产设置（[SLA 配置](/asset_modelling/os_hierarchy/os__sla_configuration/)）。Jira 只推送活动发现项（如果设置要求，还需已验证），因此重复项不会创建新的 Jira 议题（[Jira](/connectors/os_jira/os__jira_guide/)）。DefectDojo Pro 还可通过[下游连接器](/connectors/downstream/about/)将发现项推送到其他工单跟踪系统。您决定不修复的发现项可以通过[风险接受](/triage_findings/findings_workflows/os__risk_acceptance/)处理，而当工具停止报告时，重新导入会关闭发现项。

## 常见问题

### DefectDojo 能对来自两个不同扫描器的发现项去重吗？

可以。当两个工具都使用「哈希码」、「工具唯一 ID 或哈希码」或「传统」算法时，如果两个发现项具有相同的哈希码、相同的 `service` 值和匹配的端点，一个工具的发现项就会标记为另一个工具发现项的重复项。请为两个工具配置对跨工具具有相同值的字段进行哈希，例如漏洞 ID、CWE、组件名称和版本，或文件路径和行号。按工具自身唯一 ID 匹配仅适用于单一工具内。

### DefectDojo 会跨资产或跨产品去重吗？

默认不会。去重只在同一资产内比较发现项，或在测试活动隔离时在同一测试活动内比较。DefectDojo Pro 可以通过去重池以及全局组件、全局漏洞 ID 和全局位置算法跨资产匹配。

### 重新导入和去重有什么区别？

重新导入将传入报告与某一个测试中的发现项比对。匹配的结果永远不会变成新发现项，报告中缺失的发现项可以被关闭。去重随后在已创建的发现项上运行，将它们与同一资产或测试活动中的其余发现项比对。

### 哪一个发现项会被保留为原始发现项？

最早的匹配发现项。较新的发现项始终标记为重复项，且每个重复项都直接链接到同一个原始发现项。

### DefectDojo 会删除重复发现项吗？

除非您主动要求，否则不会。重复项会作为指向原始发现项的非活动发现项保留。启用「删除重复发现项」并设置「最大重复数」后，DefectDojo 会删除超出该限制的最早重复项。原始发现项永远不会被自动删除。
