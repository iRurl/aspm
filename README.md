<h1 align="center">
  <a href="https://www.defectdojo.com/">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/static/svgs/logo-darkmode.svg">
      <img src="docs/static/svgs/logo-lightmode.svg" alt="DefectDojo" width="420">
    </picture>
  </a>
</h1>

<p align="center">
  <strong>开源漏洞管理、DevSecOps 与 ASPM 平台</strong>
</p>

<p align="center">
  <a href="https://pro.demo.defectdojo.com/?utm_source=github&amp;utm_medium=readme"><strong>Pro 演示</strong></a> ·
  <a href="https://demo.defectdojo.org/?utm_source=github&amp;utm_medium=readme"><strong>社区版演示</strong></a> ·
  <a href="https://docs.defectdojo.com/">文档</a> ·
  <a href="https://join.slack.com/t/defectdojocommunity/shared_invite/zt-3l9028wlf-ezDB29D_MIh9ShXdesCHZA">Slack</a> ·
  <a href="https://community-defectdojo.tightknit.community/">社区</a> ·
  <a href="https://www.defectdojo.com/">官网</a>
</p>

<p align="center">
  <a href="https://www.owasp.org/index.php/OWASP_DefectDojo_Project"><img src="https://img.shields.io/badge/owasp-flagship%20project-orange.svg" alt="OWASP Flagship"></a>
  <a href="https://github.com/DefectDojo/django-DefectDojo/releases/latest"><img src="https://img.shields.io/github/release/DefectDojo/django-DefectDojo.svg" alt="GitHub release"></a>
  <a href="https://github.com/DefectDojo/django-DefectDojo/actions"><img src="https://github.com/DefectDojo/django-DefectDojo/actions/workflows/unit-tests.yml/badge.svg?branch=master" alt="Unit Tests"></a>
  <a href="https://github.com/DefectDojo/django-DefectDojo/actions"><img src="https://github.com/DefectDojo/django-DefectDojo/actions/workflows/integration-tests.yml/badge.svg?branch=master" alt="Integration Tests"></a>
  <a href="https://bestpractices.coreinfrastructure.org/projects/2098"><img src="https://bestpractices.coreinfrastructure.org/projects/2098/badge" alt="CII Best Practices"></a>
  <a href="https://www.youtube.com/channel/UCWw9qzqptiIvTqSqhOFuCuQ"><img src="https://img.shields.io/badge/youtube-subscribe-%23c4302b.svg" alt="YouTube Subscribe"></a>
  <a href="https://twitter.com/defectdojo/"><img src="https://img.shields.io/twitter/follow/defectdojo.svg?style=social&amp;label=Follow" alt="Twitter Follow"></a>
</p>

<p align="center">
  <a href="https://opensourcesecurityindex.io/" target="_blank" rel="noopener">
    <img src="https://opensourcesecurityindex.io/badge.svg" alt="Open Source Security Index - Fastest Growing Open Source Security Projects" width="282" height="56">
  </a>
</p>

<p align="center">
  <a href="https://pro.demo.defectdojo.com/?utm_source=github&amp;utm_medium=readme">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="readme-docs/images/pro-home-dark.png">
      <img src="readme-docs/images/pro-home-light.png" alt="The DefectDojo Pro home page: findings from each scan source, the overall risk score, and outcomes">
    </picture>
  </a>
  <br>
  <em><strong>DefectDojo Pro</strong> 首页。可在<a href="https://pro.demo.defectdojo.com/?utm_source=github&amp;utm_medium=readme">在线 Pro 演示</a>中体验。
  社区版演示地址为 <a href="https://demo.defectdojo.org/?utm_source=github&amp;utm_medium=readme">demo.defectdojo.org</a>。
  两者的登录凭据见<a href="#演示">演示</a>一节。</em>
</p>

[DefectDojo](https://www.defectdojo.com/) 是一款 DevSecOps、ASPM（应用安全态势管理）与漏洞管理工具，可编排端到端的安全测试、漏洞跟踪、去重、修复与报告。

## 演示

Pro 版：[pro.demo.defectdojo.com](https://pro.demo.defectdojo.com)

OWASP 社区版：[demo.defectdojo.org](https://demo.defectdojo.org)

两个演示环境均可使用用户名 `admin` 和密码 `1Defectdojo@demo#appsec` 登录。请注意，演示环境公开可访问且每天重置，请勿放入敏感数据。试用 DefectDojo 的一个简便方法是上传一些[示例扫描报告](https://github.com/DefectDojo/django-DefectDojo/tree/master/unittests/scans)。

## Docker Compose 快速开始

```sh
git clone https://github.com/DefectDojo/django-DefectDojo && cd django-DefectDojo && docker compose up
```

该快速开始指南会完成以下操作：

- 克隆仓库并进入目录
- 启动应用
- 在初始化器日志中获取管理员凭据。首次初始化最多可能需要 3 分钟。

如果使用 `docker compose up -d` 以分离模式运行 DefectDojo，请通过以下命令从初始化器日志中获取管理员凭据。请注意，初始化器最多可能需要 3 分钟运行。

`docker compose logs initializer | grep "Admin password:"`

## 文档

* [官方文档](https://docs.defectdojo.com/)
* [REST API](https://docs.defectdojo.com/automation/api/api-v2-docs/)
* [客户端 API 与封装库](https://docs.defectdojo.com/automation/api/api-v2-docs/#clients--api-wrappers)
* 身份认证：开源版支持本地账户。[SSO（SAML、OIDC、OAuth）、LDAP 和 MFA](https://docs.defectdojo.com/admin/sso/) 为 DefectDojo Pro 功能。
* [支持的工具](https://docs.defectdojo.com/supported_tools/parsers/)
* [如何在本地编写文档](/docs/README.md)
* [开发指南](readme-docs/DOCKER.md#以支持热重载的开发模式使用-docker-compose-运行)

## 支持的部署方式

* Pro —— SaaS 或自托管（通过 K8s 或 docker compose）。[预约演示](https://defectdojo.com/book-a-demo/open-source?utm_source=github&utm_medium=readme&utm_campaign=oss-demo-prompt&utm_content=install-options)、[联系团队](https://defectdojo.com/contact)或[以每月 100 美元起获取 Pro 版](https://cloud.defectdojo.com/onboarding?payg=1)
* 开源版 —— [docker compose](readme-docs/DOCKER.md)

## 社区、参与贡献与动态

[<img src="https://raw.githubusercontent.com/DefectDojo/django-DefectDojo/dev/docs/assets/images/DefectDojo-logo.png" alt="DefectDojo" height="50"/>](https://community-defectdojo.tightknit.community/)
[<img src="https://raw.githubusercontent.com/DefectDojo/django-DefectDojo/dev/docs/assets/images/slack-logo-icon.png" alt="Slack" height="50"/>](https://join.slack.com/t/defectdojocommunity/shared_invite/zt-3l9028wlf-ezDB29D_MIh9ShXdesCHZA)
[<img src="https://raw.githubusercontent.com/DefectDojo/django-DefectDojo/dev/docs/assets/images/Linkedin-logo-icon-png.png" alt="LinkedIn" height="50"/>](https://www.linkedin.com/company/defectdojo)
[<img src="https://raw.githubusercontent.com/DefectDojo/django-DefectDojo/dev/docs/assets/images/x_logo.jpg" alt="Twitter" height="50"/>](https://x.com/defectdojo)
[<img src="https://raw.githubusercontent.com/DefectDojo/django-DefectDojo/dev/docs/assets/images/YouTube-Emblem.png" alt="Youtube" height="50"/>](https://www.youtube.com/channel/UCWw9qzqptiIvTqSqhOFuCuQ)

欢迎访问全新的[社区门户](https://community-defectdojo.tightknit.community/)，并在 [Slack](https://join.slack.com/t/defectdojocommunity/shared_invite/zt-3l9028wlf-ezDB29D_MIh9ShXdesCHZA) 上加入 DefectDojo 社区！

在 [LinkedIn](https://www.linkedin.com/company/defectdojo)、[YouTube](https://www.youtube.com/channel/UCWw9qzqptiIvTqSqhOFuCuQ) 和 [X](https://twitter.com/defectdojo) 上关注 DefectDojo，获取平台最新动态！

## 贡献

在考虑或提交拉取请求__之前__，请先阅读我们的[贡献指南](readme-docs/CONTRIBUTING.md)，了解贡献细节与规范。

参与本项目的所有人都应遵守[行为准则](CODE_OF_CONDUCT.md)。

## 贡献者

我们由衷感谢所有贡献者。DefectDojo 之所以能发展至今，离不开下列各位的付出，而参与贡献也是理解网络安全这一复杂领域的绝佳方式。

<a href="https://github.com/DefectDojo/django-DefectDojo/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=DefectDojo/django-DefectDojo" alt="DefectDojo contributors" />
</a>

想加入他们吗？请阅读[贡献指南](readme-docs/CONTRIBUTING.md)，然后挑选一个[适合新手的问题](https://github.com/DefectDojo/django-DefectDojo/issues?q=is%3Aissue%20state%3Aopen%20label%3A%22good%20first%20issue%22)。

## Pro 版

[升级到 DefectDojo Pro！](https://defectdojo.com/pricing) Pro 超越了开源版自行搭建的方式：提供全新界面、基于风险的漏洞管理、卓越的可扩展性、API 连接器、ServiceNow、GitHub、GitLab、Azure DevOps、自动数据富化、优先级排序等更多功能！请查看定价页面底部了解全部差异化特性：[defectdojo.com/pricing](https://defectdojo.com/pricing)。

如需与团队一起了解 Pro 版，请[预约演示](https://defectdojo.com/book-a-demo/open-source?utm_source=github&utm_medium=readme&utm_campaign=oss-demo-prompt&utm_content=pro-section)。如需咨询，请发送邮件至 hello@defectdojo.com

## 关于我们

DefectDojo 由以下人员维护：
* Greg Anderson ([@devGregA](https://github.com/devgrega) | [LinkedIn](https://www.linkedin.com/in/g-anderson/))
* Matt Tesauro ([@mtesauro](https://github.com/mtesauro) | [LinkedIn](https://www.linkedin.com/in/matttesauro/) |
  [@matt_tesauro](https://twitter.com/matt_tesauro))

核心版主可协助您处理拉取请求或提供开发思路反馈：
* Cody Maffucci ([@Maffooch](https://github.com/maffooch) | [LinkedIn](https://www.linkedin.com/in/cody-maffucci))

版主可协助您处理拉取请求或提供开发思路反馈：
* Blake Owens ([@blakeaowens](https://github.com/blakeaowens))

## 名人堂
* Jannik Jürgens ([@alles-klar](https://github.com/alles-klar)) —— Jannik 长期为 DefectDojo 贡献并担任版主，在平台的多个领域做出重要贡献，在开创和优化部署方式方面发挥了关键作用。
* Valentijn Scholten ([@valentijnscholten](https://github.com/valentijnscholten) |
  [Sponsor](https://github.com/sponsors/valentijnscholten) |
  [LinkedIn](https://www.linkedin.com/in/valentijn-scholten/)) —— Valentijn 担任核心版主 3 年，贡献数量众多且影响广泛。他重构、改进并优化了代码库的许多部分，始终耐心解答问题、评审拉取请求，并在需要时伸出援手。
* Fred Blaise ([@madchap](https://github.com/madchap) | [LinkedIn](https://www.linkedin.com/in/fredblaise/)) —— Fred 在 DefectDojo 的关键时期担任核心版主，贡献代码、协助团队保持条理，并制定了重要的政策与流程。
* Aaron Weaver ([@aaronweaver](https://github.com/aaronweaver) | [LinkedIn](https://www.linkedin.com/in/aweaver/)) —— Aaron 长期为 DefectDojo 贡献并使用该平台。他主导了第二次重大界面重构，贡献包括自动化增强、CI/CD 测试活动、产品级元数据扩展等众多内容。
* Jay Paz ([@jjpaz](https://github.com/grendel513)) —— Jay 多年担任 DefectDojo 维护者，完成了 Dojo 的首次界面重构，优化了代码结构与功能，并添加了大量增强特性。
* Charles Neill ([@ccneill](https://github.com/cneill)) —— Charles 多年担任 DefectDojo 维护者，编写了 Dojo 的部分核心功能。

## 安全

请通过我们的[漏洞披露政策](readme-docs/SECURITY.md)报告安全问题。

## 许可证

DefectDojo 依据 [BSD 3-Clause 许可证](LICENSE.md)授权。
