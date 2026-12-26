## :warning: 预先审批检查 :warning:

我们不想浪费您的时间，因此如果您不确定拟议的增强功能是否符合审批标准，请在开始编写 PR 之前先提交一个议题以获得预先审批。
了解更多：https://github.com/DefectDojo/django-DefectDojo/blob/master/readme-docs/CONTRIBUTING.md#提交前预先审批

**描述**

描述此 PR 实现的功能 / 缺陷修复。
如果是新解析器，建议（重新）阅读[解析器指南](https://docs.defectdojo.com/get_started/contributing/how-to-write-a-parser/)。

**测试结果**

理想情况下，请在 `tests/` 和 `dojo/unittests` 中扩展测试套件，以覆盖此 PR 的变更。
或者，说明您已测试和未测试的内容。

**文档**

如有需要，请更新[文档目录](https://github.com/DefectDojo/django-DefectDojo/tree/dev/docs))中的相应文档。

**检查清单**

此清单供您参考。

- [ ] 确保将 PR rebase 到最新的 `dev` 分支之上。
- [ ] 所有 PR（无论功能还是缺陷修复）均提交到 `dev` 分支。
- [ ] 为 PR 起一个有意义的名称，因为它可能会出现在发布说明中。
- [ ] 代码符合 Ruff 规范（见 [ruff.toml](../ruff.toml)）。
- [ ] 代码兼容 Python 3.13。
- [ ] 如果是新功能而非缺陷修复，请在此 PR 中包含 https://github.com/DefectDojo/django-DefectDojo/tree/dev/docs 中的相应文档。
- [ ] 模型变更必须在 dojo/db_migrations 目录中包含必要的迁移文件。
- [ ] 在单元测试中添加适用的测试。
- [ ] 添加适当的标签以对 PR 进行分类。

**补充信息**

提交拉取请求时，请清除以下所有内容，这些内容仅供您参考。

版主：当前 PR 可接受的标签：
- Import Scans（适用于新扫描器/导入器）
- enhancement
- performance
- feature
- bugfix
- maintenance（即 chores）
- dependencies
- New Migration（当 PR 引入数据库迁移时）
- settings_changes（当 PR 在 settings.dist.py 中引入变更或新设置时）

# 贡献者：Git 技巧
## 在 dev 分支上变基
如果您开始工作后 `dev` 分支发生了变化，请在当前 `dev` 之后对您的分支进行变基。

在您的工作分支 `mybranch` 上：
```
git rebase dev mybranch
```
如发生冲突：
```
 git mergetool
 git rebase --continue
 ```

当本地分支一切正常后，强制推送到您的 `myOrigin` 远端：
```
git push myOrigin --force-with-lease
```

取消全部操作：
```
git rebase --abort
```


## 压缩提交
```
git rebase -i origin/dev
```
- 将要压缩掉的提交前的 `pick` 替换为 `fixup`
- 如果要修改提交信息，将第一个提交前的 `pick` 替换为 `reword`
- 保存文件并退出编辑器

强制推送到您的 `myOrigin` 远端：
```
git push myOrigin --force-with-lease
```
