---
title: 资产健康等级
description: DefectDojo 如何计算资产健康等级
aliases:
  - /en/working_with_findings/organizing_engagements_tests/product_health_grade
  - /asset_modelling/pro_hierarchy/product_health_grade/
  - /en/asset_modelling/pro_hierarchy/product_health_grade/
---
DefectDojo 可以根据资产中包含的发现项数量计算健康等级，等级从 A 到 F 排列。

请注意，只有**活动和已验证**的发现项会影响资产等级，未验证的发现项不会产生影响。

## 等级计算

每个资产等级从 100 分开始（无发现项时）。

计算时首先查看资产中发现项的最高**严重程度**，并将资产健康度降至一个基础分值：

| **发现项最高严重程度** | **最高等级分** |
| --- | --- |
| **严重** | **40** |
| **高** | **60** |
| **中** | **80** |
| **低** | **95** |

随后，每增加一个发现项，再按以下规则扣分：

| **新增发现项的严重程度** | **扣减分值** |
| --- | --- |
| **严重** | **5** |
| **高** | **3** |
| **中** | **2** |
| **低** | **1** |
