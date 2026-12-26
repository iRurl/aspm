# 发布 Defect Dojo

### 概述

每个版本都从 `dev` 分支切出。共有两种类型，遵循相同的流程：

1. **每月次要版本**（`x.y.0`）
2. **每周补丁版本**（`x.y.100`、`x.y.200`、……）

发布计划决定下一个是哪一种。依赖更新、缺陷修复和安全补丁（包括紧急补丁）都从 `dev` 进入下一个版本。缺陷修复没有单独的分支，也没有从 `master` 切出的热修复分支。

随后发布流程会：

- 从 `dev` 创建 `release/merge-dev-into-master-x.y.z` 分支，并创建将其合并到 `master` 的 PR（`Release-1`）
- 为版本打标签、构建 Docker 镜像并推送到 Docker Hub（`Release-2`）
- 将 `master` 中的变更合并回 `dev`，使两者保持同步（`Release-3`）

# 开始之前

- 确保 `dev` 分支恰好包含你要发布的内容。
- 确保 [os_upgrading](../docs/content/releases/os_upgrading) 中有关于升级到该新版本时任何特定操作说明的章节。

- 删除相同版本号的现有草稿版本
release drafter 与我们的发布流程并不完全匹配，因此请删除它已创建的具有相同版本号的所有草稿。

- 前往 [Releases](https://github.com/DefectDojo/django-DefectDojo/releases)，删除与今天计划发布的版本具有相同版本号的所有草稿版本。

![image](https://user-images.githubusercontent.com/4426050/149619158-a467170d-5c5a-4311-a0db-31a825e8d5dd.png)

如有需要，你可以将草稿版本的内容复制到别处备用。这一步并非必需，因为在下面的最后一步中，我们会使用 release drafter 生成正确的内容并关联到正确的版本。

如果不删除现有的草稿版本，最终会出现多个相同版本的草稿：一个包含发布说明，另一个包含 helm chart。从干净的状态开始并按以下步骤操作更为稳妥。

# 创建合并到 `master` 的 PR

运行 `Release-1: Create PR for master` action。`from_branch` 保持 `dev`（唯一选项），并输入版本号：次要版本为 `x.y.0`，补丁版本为 `x.y.100` / `x.y.200` / ……。

![image](https://user-images.githubusercontent.com/4426050/149574288-a4056fb9-859c-413e-9f60-bc59894b0528.png)

该 action 会从 `dev` 创建 `release/merge-dev-into-master-x.y.z` 分支，在其中更新版本号，去掉 helm chart 版本中的 `-dev` 后缀，并向 `master` 发起 PR。

确认 PR 已创建，并检查其中的提交是否合理：

![image](https://user-images.githubusercontent.com/4426050/149576847-df4d8347-af08-49dc-ab21-ad19ea37b3cd.png)

![image](https://user-images.githubusercontent.com/4426050/149576899-e9fc1d91-de78-4126-a12d-cc6a6fe39d1b.png)


# 将 PR 合并到 master

前往提交列表底部，点击 `Update versions in application files` 提交，检查版本号更新。

![image](https://user-images.githubusercontent.com/4426050/149577123-572cc6dd-7bf3-44ad-af58-ab6e46905558.png)

不要等待 CI。发布 PR 和合并回 PR 只要没有冲突就尽快合并，以节省时间和 runner 成本。CI 会有意跳过它们：当 PR 的头分支以 `release/merge-` 开头且带有 `release-management` 标签（两个发布 action 都会添加该标签）时，PR 会被跳过；当推送的分支以 `release/merge-` 开头，或提交是 GitHub 针对此类 PR 生成的合并提交时，推送会被跳过。其他 DefectDojo 仓库也采用相同的规则。

通过*创建合并提交*合并到 `master`。切勿 squash 提交！

![image](https://user-images.githubusercontent.com/4426050/149577269-d51fe1ee-ba0d-4a9b-94e7-ec286954b5e2.png)

# 发布版本并推送 Docker 镜像

运行 `Release-2: Tag, Release, Push` action：

![image](https://user-images.githubusercontent.com/4426050/149578985-879118e1-c9d2-4767-a366-f417041debab.png)

该 action 将：

- 将 `master` 分支的 HEAD 打上新版本标签，例如截图中的 2.7.0。
- 基于该标签创建新版本
- 为该版本生成 helm chart 并作为版本资产上传
- 更新 `helm-charts` 分支中存储的 `helm` 仓库
- 构建 `django` 和 `nginx` Docker 镜像并推送到 [Docker Hub](https://hub.docker.com/orgs/defectdojo/repositories)

观察 action 的输出，确保没有错误。

验证结果：
- 前往 [Release](https://github.com/DefectDojo/django-DefectDojo/releases) 检查新版本
- 检查 helm chart 是否已附加：

![image](https://user-images.githubusercontent.com/4426050/149618426-9d2c145f-89f4-4d22-9cb6-b020e7bd2fc2.png)

- 我们将在后面的步骤中填写发布说明
- 查看 [Docker Hub](https://hub.docker.com/orgs/defectdojo/repositories) 确认 Docker 镜像是否已上传

![image](https://user-images.githubusercontent.com/4426050/149618481-51f4fa73-8611-4477-9ac4-3a6013778ab6.png)

![image](https://user-images.githubusercontent.com/4426050/149618495-97dd7452-492e-49a8-a8a3-dd93ee4505cf.png)

# 使 `dev` 与 `master` 保持同步

为避免合并冲突和分支间偏离，我们必须让 `dev` 重新与 `master` 同步。此步骤还会将 `dev` 设为下一个计划发布的版本，并加上 `-dev` 后缀。

运行 `Release-3: PR for merging master into dev` action。输入你刚发布的版本以及 `dev` 的下一个版本（`x.y.z-dev`）。

![image](https://user-images.githubusercontent.com/4426050/149618563-05707161-7111-4ba9-ad18-6239f66c3aa5.png)

检查 PR 和版本号更新。

![image](https://user-images.githubusercontent.com/4426050/149618605-fd94b6a8-d348-4fc5-8eaf-92f23b1b54b7.png)

此 PR 不会运行测试（见上文），因此只要没有冲突就尽快合并。

使用*合并提交*合并 `Release: Merge back x.y.z into dev from: release/merge-master-into-dev-x.y.z` 这个 PR。切勿 squash 提交！

![image](https://user-images.githubusercontent.com/4426050/149618642-276fffca-7e6f-4c51-bd9b-52bb5628cb7b.png)

# 发布版本并附上发布说明

### 生成发布说明
因为我们已经将发布 PR 合并到 master，release drafter 已被触发。检查其输出，确认它是否创建了新的或更新了已有的 x.y.z 草稿版本。

![image](https://user-images.githubusercontent.com/4426050/149619597-4cc655a6-0476-40d2-a1b5-34eebdf9f64f.png)

![image](https://user-images.githubusercontent.com/4426050/149619614-728736a4-e58f-4792-9b27-ead24ec07fc4.png)

每个版本都来自 `dev`，因此上一个版本就是生成说明的正确起点：它会列出自那时以来合并的 PR。

![image](https://user-images.githubusercontent.com/4426050/149619779-1d065baf-be09-41b7-a54c-b2676948a6cb.png)

如果说明需要从其他版本开始，请运行 `Release Drafter (custom range)` action，并将 `filter-by-range` 设为该版本，例如 `3.1.0`。先用 `dry-run` 确认变更集的起点。

作为收尾，请确保版本名称中的 emoji 存在。我们对安全版本有专门的 emoji，可参考之前的安全版本：

![image](https://user-images.githubusercontent.com/4426050/149619999-0d601ec7-7f91-4399-b396-5f11ebab3b55.png)

![image](https://user-images.githubusercontent.com/4426050/149620011-b2a26d88-0c1c-49c9-9b3c-17d876532d8a.png)

### 发布版本

现在一切应已就绪，包括发布说明。那就发布吧！

- 前往 [Release](https://github.com/DefectDojo/django-DefectDojo/releases)
- 点击刚创建的版本的“edit”图标
- 发布：

![image](https://user-images.githubusercontent.com/4426050/149619971-262104a7-55e6-4dc7-80f8-988c28d1b3ad.png)

# 在社交媒体上宣传

[@madchap](https://github.com/madchap) 创建了一条自动化流水线，会将新版本发布到 #defectdojo Slack 频道、DefectDojo 的 Twitter 以及 LinkedIn。
