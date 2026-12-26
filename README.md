# BuQue（补阙）0.1.8 二次开发纯净源码工程

## 用 Docker Compose 部署（新机器直接跑）

服务器装好 Docker 与 Docker Compose 后，三条命令即可启动整个项目（数据库 + 后端 + 前端，从纯源码构建）：

```bash
git clone -b buque https://github.com/iRurl/aspm.git
cd aspm
docker compose up -d --build
```

启动完成后：
- 访问地址：`http://<服务器IP>:8080`
- 管理员账号：`admin`
- 初始密码：`Admin@2026`（由 `init-admin` 一次性任务自动初始化，初始化前会等待应用健康检查通过；只有第一次会设置该密码，之后重启或重复执行 `docker compose up -d` 不会覆盖你后来改过的密码）

常用命令：
```bash
docker compose logs -f app      # 查看应用日志
docker compose restart app      # 重启应用
docker compose down             # 停止服务（业务数据保留在 ./data 目录）
```

可选配置：
- 修改端口：编辑 `docker-compose.yml` 中 `app.ports` 的 `"8080:8080"`（左边改成宿主机想要的端口）。
- 可选启动 SonarQube（社区版占用内存较大，默认不启动）：`docker compose --profile sonarqube up -d --build`（端口 9000）。

---

