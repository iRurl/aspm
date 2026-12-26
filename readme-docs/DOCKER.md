# 使用 Docker Compose 运行

本仓库中的 docker-compose.yml 文件可直接在本地环境中评估 DefectDojo，功能完整。

尽管 Docker Compose 是在生产环境中部署容器化 DefectDojo 的受支持安装方式之一，但 docker-compose.yml 文件未经针对具体情况的定制，并不适用于生产环境。

[生产环境运行](https://docs.defectdojo.com/get_started/open_source/running-in-production/) 就如何调整以获得更好的性能与运维可靠性给出了建议。

[配置](https://docs.defectdojo.com/get_started/open_source/configuration/) 说明了调整设置与环境变量的不同方式。

`linux/amd64` 的 Docker 镜像发布在 https://hub.docker.com/u/defectdojo。`linux/arm64` 的实验性构建自 2.45.0 起提供。


# 前置条件

*  Docker 版本
    *  使用 docker compose 安装至少需要 Docker 19.03.0 和 Docker Compose 1.28.0。如果在运行 docker compose 时遇到版本错误，请参阅下文的“检查 Docker 版本”。
*  BuildKit
    *  Dockerfile 需要 [BuildKit](https://docs.docker.com/build/buildkit/)，自 Docker 23.0 起默认启用。如果你使用的是更早的版本，请在构建前用 `DOCKER_BUILDKIT=1` 启用它。
*  代理
    *  如果你位于企业代理之后，请参阅 https://docs.docker.com/network/proxy/ 。


# 通过 Docker Compose 安装 - 简介

DefectDojo 需要多个 Docker 镜像才能运行。其中有两个依赖 DefectDojo 代码：

*  django 服务 - defectdojo/defectdojo-django 镜像
*  nginx 服务 - defectdojo/defectdojo-nginx 镜像

nginx 镜像基于 django 镜像构建。

在运行应用之前，建议先构建本地镜像，以确保你使用的镜像与当前代码库一致。
如果未构建镜像就运行应用，应用将基于以下内容运行：
*  docker 缓存中已有的、此前在本地构建的镜像
*  否则，从 dockerhub 拉取的镜像
    *  https://hub.docker.com/r/defectdojo/defectdojo-django
    *  https://hub.docker.com/r/defectdojo/defectdojo-nginx


# 通过 Docker Compose 安装

## 命令

常用命令简介：

- `docker compose build` - 构建 Docker 镜像，可在构建过程中传入额外参数，例如 `docker compose build --no-cache`。
- `docker compose up` - 在前台启动 Docker 容器。
- `docker compose up -d` - 在后台启动 Docker 容器。
- `docker compose stop` - 停止 Docker 容器，可在停止过程中传入额外参数。
- `docker compose down` - 停止并移除 Docker 容器，可在停止和移除过程中传入额外参数。

## 脚本

有 2 个 shell 脚本可以让操作更轻松：

- `./run-unittest.sh` - 用于运行指定单元测试类的实用脚本。
- `./run-integration-tests.sh` - 用于运行指定集成测试的实用脚本。


# 通过 Docker Compose 安装 - 构建并运行应用

## 构建镜像

要构建镜像并放入本地 docker 缓存，请运行：

```zsh
docker compose build
```

要构建单个镜像，请运行：

```zsh
docker compose build uwsgi
```
或

```
docker compose build nginx
```

> **_注意：_**  可以在文件夹 "/docker/extra_fixtures" 中添加额外的 fixtures。

## 以发布模式使用 Docker Compose 运行
要基于此前构建的镜像（如果本地未构建过，则基于已发布的镜像，见[镜像仓库](#image-registry)）运行应用，请执行：

```zsh
docker/setEnv.sh release
docker compose up
```

这将仅根据 docker-compose.yml 运行应用。

在这种配置下，每次改动代码后都需要重新构建 django 和/或 nginx 镜像，并重启容器。


## 以支持热重载的开发模式使用 Docker Compose 运行

开发时请使用：

```zsh
docker/setEnv.sh dev
docker compose build
docker compose up
```

这将基于 docker-compose.yml 与 docker-compose.override.dev.yml 合并后的配置运行应用。

*  挂载卷以在主机与容器之间同步：
    *  静态资源（nginx 容器）
    *  python 代码（uwsgi 和 celeryworker 容器）。

*  entrypoint-uwsgi-dev.sh 中的 `--py-autoreload 1` 参数使 uwsgi 为 **uwsgi** 容器处理 python 热重载。
*  **celeryworker** 容器的热重载通过 `watchdog` 包中的 `watchmedo` 实现。
*  `.html` 和 `.tpl` 文件的改动也会触发重新加载。

```
docker compose restart celeryworker
```

*  postgres 端口被转发到主机，以便你从容器外部访问数据库。

要更新由 nginx 提供的静态资源，只需按 ctrl + F5 刷新浏览器即可。


*关于卷权限的说明*

*如果在挂载卷时遇到权限问题，一种解决方法是修改 Dockerfile.django 中的 `USER 1001`，使其与你的用户 uid 一致，然后重新构建镜像。使用以下命令获取你的用户 ID：*

```
id -u
```

## 以支持 debugpy（远程调试）的开发模式使用 Docker Compose 运行

一些用户发现使用 debugpy 很有价值。关于如何配置的简短指南见[此处](https://testdriven.io/blog/django-debugging-vs-code/)

## 访问应用
访问 <http://localhost:8080>，你可以使用用户名 admin 登录。
要查看管理员密码，请运行以下命令，查看 initializer 容器控制台输出的最开头部分：

```zsh
docker compose logs initializer | grep "Admin password:"
```

请务必记下生成的第一组密码，因为重启应用时会用到它。

## 修改密码的选项
* 如果你没有管理员密码，可使用下面的命令修改密码。
* 启动容器后，在同一目录中再打开一个终端标签页。

```zsh
docker compose exec -it uwsgi ./manage.py changepassword admin
```

或者，你可以运行下面的命令，用一条命令修改管理员密码。适用于自动化场景。
```zsh
docker compose exec uwsgi ./manage.py shell -c 'from django.contrib.auth.models import User; u = User.objects.get(username="admin"); u.set_password("Password123!"); u.save()'
```

# 日志
对于 docker compose 发布模式，日志级别为 INFO；其他模式下为 DEBUG。日志在 `settings.dist.py` 中配置，可通过 `local_settings.py` 进行调整，见 [template for local_settings.py](../dojo/settings/template-local_settings))。例如，可以在 local_settings.py 文件中将去重日志记录器设为 DEBUG：


```
LOGGING['loggers']['dojo.specific-loggers.deduplication']['level'] = 'DEBUG'
```

或者直接修改 `settings.dist.py`，但这样做会增加上游更新 `settings.dist.py` 时产生冲突的风险。

```
          'dojo.specific-loggers.deduplication': {
            'handlers': ['console'],
            'level': 'DEBUG',
            'propagate': False,
        }
```

## Debug Toolbar
[Django Debug Toolbar](https://github.com/jazzband/django-debug-toolbar) 可通过 `DD_DJANGO_DEBUG_TOOLBAR_ENABLED` 环境变量启用。
该工具栏可用于调试 SQL 查询，并显示其他一些有用信息。切勿在生产环境中启用它。


# 显式版本控制
## 禁用数据库初始化
可通过导出 `export DD_INITIALIZE=false` 来禁用 initializer 容器。

这样在重新运行应用时数据库将保持不变，保留你此前的设置和管理员密码。

## 版本控制
要在构建镜像和运行容器时使用特定版本，请设置环境：
*  对于 nginx 镜像：`NGINX_VERSION=x.y.z`
*  对于 django 镜像：`DJANGO_VERSION=x.y.z`

构建时会将镜像标记为 "x.y.z"，随后即可基于特定标签的镜像运行应用。

*  查看已打标签的镜像：

```
$ docker compose images
CONTAINER               REPOSITORY                     TAG                 IMAGE ID            SIZE
dd-nginx-1              defectdojo/defectdojo-nginx    latest              b0a5f30ab01a        193MB
...

or

$ docker images
REPOSITORY                     TAG                 IMAGE ID            CREATED             SIZE
defectdojo/defectdojo-nginx    1.0.0               bc9c5f7bb4e5        About an hour ago   191MB
...
```

*  查看容器正在运行哪些带标签的镜像：

```
$ docker compose ps
NAME                    IMAGE                                 COMMAND                  SERVICE            CREATED              STATUS              PORTS
dd-nginx-1              defectdojo/defectdojo-nginx:latest    "/entrypoint-nginx.sh"   nginx              About a minute ago   Up About a minute   0.0.0.0:8080->8080/tcp, [::]:8080->8080/tcp,
...

or

$ docker ps
CONTAINER ID        IMAGE                                 COMMAND                  CREATED             STATUS              PORTS                                NAMES
aedc404d6dee        defectdojo/defectdojo-nginx:1.0.0     "/entrypoint-nginx.sh"   2 minutes ago       Up 2 minutes        80/tcp, 0.0.0.0:8080->8080/tcp       django-defectdojo_nginx_1
...
```

## 镜像仓库
`docker-compose.yml` 通过 DefectDojo, Inc. 运营的 `registry.defectdojo.com` 拉取 DefectDojo 镜像，以免占用你的 Docker Hub 拉取配额。该地址不存储任何镜像：镜像层直接来自 Docker Hub。每次拉取都会记录日志（时间、镜像、Docker 客户端和 IP 地址）。IP 地址用于识别组织或网络，并在三天内删除，其余记录最多保留 13 个月。DefectDojo 利用这些日志了解哪些组织下载了 DefectDojo，并可能就产品联系他们或征求反馈。详情（包括如何退订联系或删除你的数据）见[隐私政策](https://defectdojo.com/privacy-policy)第 1.4 节。

要直接从 Docker Hub 或你自己的镜像仓库拉取，请在运行 Docker Compose 之前设置 `DD_IMAGE_REGISTRY`（在 shell 中或在 `.env` 文件中）：

```zsh
export DD_IMAGE_REGISTRY=docker.io            # Docker Hub
export DD_IMAGE_REGISTRY=mirror.example.com   # or your own registry mirror
```

你在本地构建的镜像使用相同名称打标签，因此无论采用哪种方式，构建和运行都完全一致。

## 清理 Docker Compose

移除所有容器

```zsh
docker compose down
```

移除所有容器、网络以及数据库卷

```zsh
docker compose down --volumes
```

# 使用 https 通过 Docker Compose 运行

## 使用你自己的证书
要使用 https 保护应用，请按以下步骤操作
*  生成无密码的私钥
*  生成 CSR（证书签名请求）
*  由证书颁发机构对 CSR 进行签名
*  将私钥和证书放在 nginx 文件夹下
*  将你的密钥复制到 ../nginx/nginx_TLS.conf：
```
        server_name                 your.servername.com;
        ssl_certificate             /etc/nginx/ssl/nginx.crt
        ssl_certificate_key        /etc/nginx/ssl/nginx.key;
```
*在 docker-compose.override.https.yml 中将 GENERATE_TLS_CERTIFICATE 设为 != True
* 防止其他用户访问你的私钥：
```
chmod 400 nginx/*.key
```

* 使用以下命令运行 defectDojo：
```
rm -f docker-compose.override.yml
ln -s docker-compose.override.https.yml docker-compose.override.yml
docker compose up
```

## 即时生成证书
* 你可以即时生成证书（无需有效域名等）

* 使用以下命令运行 defectDojo：
```
rm -f docker-compose.override.yml
ln -s docker-compose.override.https.yml docker-compose.override.yml
docker compose up
```

默认的 https 端口是 8443。

要更改端口：
- 更新 `nginx.conf`
- 更新 `docker-compose.override.https.yml` 或在环境中设置 DD_TLS_PORT
- 重启应用

注意：某些第三方软件可能需要更改 Dockerfile.nginx 中暴露的端口，因为它们在发布应用时依赖 docker compose 的声明来发现要映射的端口。


# 通过 Docker Compose 运行测试
单元测试位于 `dojo/unittests`

集成测试位于 `tests`


## 运行单元测试

### 全部测试
这将运行所有单元测试，并保持 uwsgi 容器运行：

```
docker/setEnv.sh unit_tests
docker compose up
```

### 部分测试
如果你想进入容器运行更多测试或单个测试用例，请将 setEnv 保持在 normal 或 dev 模式：
```
docker/setEnv.sh dev
docker compose up
```
然后
```
docker exec -it uwsgi /bin/bash
```
你现在已进入容器内部。
重新运行所有测试：

```
python manage.py test unittests --keepdb
```

运行某个 python 文件中的所有测试。示例：

```
python manage.py test unittests.tools.test_dependency_check_parser --keepdb
```

运行单个测试。示例：

```
python manage.py test unittests.tools.test_dependency_check_parser.TestDependencyCheckParser.test_parse_file_with_no_vulnerabilities_has_no_findings --keepdb
```

对于 docker compose 技术栈，有一个便捷脚本（`run-unittest.sh`）可运行单个测试类。
你需要提供一个测试用例（`--test-case`）。示例：

```
./run-unittest.sh --test-case unittests.tools.test_stackhawk_parser.TestStackHawkParser
```

## 运行集成测试
这将运行所有集成测试，并保持容器运行：

```
docker/setEnv.sh integration_tests
docker compose up
```

注意：首次运行时，数据库初始化耗时可能过长，导致测试无法成功。此时需要等待 initializer 容器结束，然后重新运行 `docker compose up`

查看日志：
```
docker compose logs -f integration-tests
```

### 在开发模式下运行单个集成测试

如果你的开发栈已经在运行（`docker/setEnv.sh dev && docker compose up`），无需切换环境即可运行单个集成测试。
dev override 中包含一个位于 Docker Compose profile 之后的 `integration-tests` 服务，因此在正常的 `docker compose up` 期间不会启动。

运行测试前，请确保开发容器已启动且状态健康：

```
./run-integration-test-dev.sh tests/finding_test.py
```

这会针对你正在运行的开发栈启动集成测试运行容器，并在完成后将其销毁。
请注意，测试数据会写入你的开发数据库——集成测试会尝试自行清理。

# 检查 Docker 版本

运行以下命令以确定 docker 和 docker compose 的版本：

```zsh
$ docker version
Client:
 Version:      17.09.0-ce
 API version:  1.32
 Go version:   go1.8.3
 Git commit:   afdb6d4
 Built:        Tue Sep 26 22:42:45 2017
 OS/Arch:      linux/amd64

Server:
 Version:      17.09.0-ce
 API version:  1.32 (minimum version 1.12)
 Go version:   go1.8.3
 Git commit:   afdb6d4
 Built:        Tue Sep 26 22:41:24 2017
 OS/Arch:      linux/amd64
 Experimental: false

$ docker compose version
Docker Compose version 1.18.0, build 8dd22a9
docker-py version: 2.6.1
CPython version: 2.7.13
OpenSSL version: OpenSSL 1.0.1t  3 May 2016
```

在这种情况下，docker（版本 17.09.0-ce）和 docker compose（1.18.0）都需要更新。

按照[Docker 官方文档](https://docs.docker.com/install/)为你的操作系统安装最新版 Docker。对于 docker 命令，大多数操作系统都有内置更新机制，例如 "apt upgrade"。
