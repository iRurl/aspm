我们非常感谢所有
[贡献者](https://github.com/DefectDojo/django-DefectDojo/graphs/contributors)。

我们还要特别感谢 Michael Dong 和 Fatimah
Zohra，他们在 DefectDojo 开源之前就为其做出了贡献。

# 提交问题

## 报告缺陷

提交之前，请先执行 `git pull`，确保你使用的是最新代码。

请附上你的操作系统名称、操作系统版本号（如 16.04、18.6 等），以及你所使用的 DefectDojo 安装方式（setup.bash、docker、k8s 等）。

缺少上述信息的缺陷报告将被关闭。

# 为 DefectDojo 做贡献

修改 DefectDojo 时，请留意以下几点。

## 提交前预先审批

我们不想浪费你的时间，因此如果你不确定拟议的改进是否符合批准标准，请在开始编写 PR 之前先提交一个 issue 以获得预先批准。如获批准，我们会为你的 issue 添加
`enhancement-approved` 标签，然后你就可以开始实现了。

以下是我们今后会支持和不会支持的一些代表性示例。如果你有建议或其他反馈，欢迎在 [DefectDojo 社区 Slack](https://defectdojocommunity.slack.com/join/shared_invite/zt-3l9028wlf-ezDB29D_MIh9ShXdesCHZA#/shared-invite/email) 的 `#02-help` 频道中告诉我们。

**可接受的示例：**

* 为当前尚不支持的工具新增解析器
* 修复现有解析器或其他核心功能的缺陷
* 解决安全漏洞
* 添加或改进测试

**建议先获得预先审批的示例：**

* 为补充发现项可采集的数据而新增文本字段
* 改进筛选/排序能力
* 让现有界面更直观的细微改动

**不会获批的示例：**

* 为支持新的第三方集成而新增 API 路由
* 为支持新的发现项字段或其他功能而新增模型
* 在界面中新增用于收集额外元数据的页面

## 编写新解析器

关于如何编写解析器，请参阅[解析器指南](https://docs.defectdojo.com/get_started/contributing/how-to-write-a-parser/)。

## 修改 DefectDojo 与测试

请使用[这些测试脚本](../tests)来测试你的改动。这些脚本也是我们在[集成测试](DOCKER.md#run-the-tests-with-docker)中运行的脚本。

对于需要额外设置的改动，现在可以使用 local_settings.py 文件。更多信息请参阅下方的日志章节。

## 更新性能测试的查询次数

`unittests/test_importers_performance.py` 中的导入器性能测试会断言预期的数据库查询次数和异步任务次数。如果你的改动影响了导入行为（例如增加查询或改变 celery 任务的使用方式），可能需要更新这些次数。

运行更新脚本以刷新预期次数：

```bash
python3 scripts/update_performance_test_counts.py
```

该脚本会同时运行 `TestDojoImporterPerformanceSmall`（v2 端点）和 `TestDojoImporterPerformanceSmallLocations`（v3 位置），采集实际次数，并在与预期不符时更新测试文件。

更新后验证所有测试是否通过：

```bash
python3 scripts/update_performance_test_counts.py --verify
```

## Python3 版本
出于兼容性考虑，dev 分支中的代码应符合 python3.13 规范。

## 数据库迁移
当数据库模型发生变更时，需要执行数据库迁移。可以使用类似
`docker compose exec uwsgi bash -c "python manage.py makemigrations"` 的命令生成迁移。
这会在 `dojo/db_migrations` 文件夹中生成一个新文件，可提交至 `git`
如果你在 Defect Dojo 的 fork 中进行下游数据库模型变更，请注意与上游迁移不同步的风险。
在升级到较新版本的 Defect Dojo 之前，需要具备 [Django Migrations](https://docs.djangoproject.com/en/5.0/topics/migrations/) 的相关知识来协调这些迁移。

### 线性迁移历史

DefectDojo 使用 [django-linear-migrations](https://github.com/adamchainz/django-linear-migrations) 来维护线性的迁移历史，避免合并迁移冲突。

**这对你的影响：**
- 运行 `makemigrations` 时，`dojo/db_migrations/` 中的 `max_migration.txt` 文件会自动更新
- 该文件记录最新的迁移，必须与你的迁移文件一并提交
- 如果你在特性分支上工作，而 `dev` 分支新增了迁移，可能会遇到 `max_migration.txt` 的合并冲突

**解决迁移冲突：**

如果在 rebase 或合并过程中遇到 `dojo/db_migrations/max_migration.txt` 冲突，请重命名迁移文件，并更新 max_migrations.txt 使其包含你分支中最新迁移的名称。也可以尝试在 `uwsgi` 容器内运行 `python manage.py rebase_migration dojo`，但这需要费些周折地选择性启动容器并切换分支。

## 提交 Pull Request

在向 DefectDojo 提交拉取请求之前，请考虑以下事项。

0. 除非与维护者另有商定，否则 PR 应基于 `dev` 分支

0. 确保安装能够正常运行。

0. [这些测试脚本](../tests)中的所有测试都应通过。

0. 所有提交的代码应符合 [__PEP8 规范__][pep8]。

0. 关于如何在提交前用 flake8 轻松检查 pep8，请参阅 [flake8 built-in commit hooks]。

0. Pull request 应提交到 `dev` 分支。缺陷修复和新功能都应提交到该分支。

0. 在 dev 分支中，代码应符合 python 3.13 规范。

[dojo_settings]: /dojo/settings/settings.dist.py "DefectDojo settings file"
[pep8]: https://www.python.org/dev/peps/pep-0008/ "PEP8"
[flake8 built-in commit hooks]: https://flake8.pycqa.org/en/latest/user/using-hooks.html#built-in-hook-integration


## 代码审查流程

在审查过程中，一位或多位审查者可能会对你的改动提出反馈。
审查者要求修改的内容应保持在 PR 的范围内。
请勿在未经讨论的情况下直接解决评论。如果你决定不采纳某项建议修改，
请务必简短回复说明原因，以便大家达成一致。如果理由可以被接受，
审查者便可解决该评论。
