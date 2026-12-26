#!/usr/bin/env bash
# BuQue（补阙）二开源码一键 Docker 部署脚本（适用于全新 Linux 服务器）
#
# 用法一（在新机器任意目录一键拉取并部署）：
#   curl -fsSL https://raw.githubusercontent.com/iRurl/aspm/buque/deploy.sh -o deploy.sh
#   bash deploy.sh
#
# 用法二（已 clone 源码仓库）：
#   git clone -b buque https://github.com/iRurl/aspm.git
#   cd aspm
#   bash deploy.sh
#
# 可选环境变量：
#   APP_DIR=/opt/buque          未在源码目录时克隆到的目标目录（默认 ./buque-app 或当前源码目录）
#   HTTP_PORT=8080              访问端口（默认 8080，若被占用自动顺延并写入 .env）
#   REPO_BRANCH=buque           拉取的源码分支（默认 buque）
#   GIT_REPO=https://github.com/iRurl/aspm.git
#   WITH_SONARQUBE=0            设为 1 时同时部署 SonarQube 社区版（默认关闭以节省内存，约需 2.5GB+ 额外内存）
#   RESET_ADMIN=0               设为 1 时强制把 admin 密码重置为 Admin@2026（默认仅首次初始化设置一次）
#   SKIP_INSTALL_DOCKER=0       设为 1 时不自动安装 Docker（使用已有 Docker）
set -euo pipefail

REPO_URL="${GIT_REPO:-https://github.com/iRurl/aspm.git}"
REPO_BRANCH="${REPO_BRANCH:-buque}"
ADMIN_INIT_PASSWORD="Admin@2026"

log()  { printf '\033[1;36m[deploy]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[warn]\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31m[error]\033[0m %s\n' "$*" >&2; exit 1; }

# ---------- 0. 定位或自动拉取源码工程 ----------
if [ -f "Dockerfile" ] && [ -d "backend" ] && [ -d "frontend" ] && [ -f "backend/pom.xml" ]; then
  PROJECT_DIR="$(pwd)"
else
  PROJECT_DIR="${APP_DIR:-$(pwd)/buque-app}"
  if [ ! -f "$PROJECT_DIR/backend/pom.xml" ]; then
    log "当前目录不是源码工程，准备从 $REPO_URL ($REPO_BRANCH) 拉取源码到 $PROJECT_DIR"
    command -v git >/dev/null 2>&1 || {
      if command -v apt-get >/dev/null 2>&1; then sudo apt-get update -qq && sudo apt-get install -y -qq git curl ca-certificates;
      elif command -v dnf >/dev/null 2>&1; then sudo dnf install -y git curl ca-certificates;
      elif command -v yum >/dev/null 2>&1; then sudo yum install -y git curl ca-certificates;
      elif command -v pacman >/dev/null 2>&1; then sudo pacman -Sy --noconfirm git curl ca-certificates;
      else die "未安装 git，请先手动安装 git"; fi
    }
    command -v curl >/dev/null 2>&1 || { command -v apt-get >/dev/null 2>&1 && sudo apt-get install -y -qq curl ca-certificates; }
    if [ -d "$PROJECT_DIR/.git" ]; then
      git -C "$PROJECT_DIR" fetch --depth 1 origin "$REPO_BRANCH" && git -C "$PROJECT_DIR" checkout -B "$REPO_BRANCH" "origin/$REPO_BRANCH"
    else
      git clone --depth 1 -b "$REPO_BRANCH" "$REPO_URL" "$PROJECT_DIR"
    fi
  else
    log "复用已有源码目录：$PROJECT_DIR"
  fi
fi
cd "$PROJECT_DIR"
log "源码目录：$PROJECT_DIR"

# ---------- 1. sudo 与权限工具 ----------
SUDO=""
if [ "$(id -u)" -ne 0 ]; then
  if command -v sudo >/dev/null 2>&1; then
    SUDO="sudo"
  fi
fi

# ---------- 2. 检查/自动安装 Docker 与 Compose 插件 ----------
has_compose() {
  $SUDO docker compose version >/dev/null 2>&1 || command -v docker-compose >/dev/null 2>&1
}

install_docker() {
  log "未检测到 Docker，开始自动安装..."
  if command -v curl >/dev/null 2>&1 && curl -fsSL --connect-timeout 10 https://get.docker.com -o /tmp/get-docker.sh; then
    $SUDO sh /tmp/get-docker.sh || true
  fi
  if ! command -v docker >/dev/null 2>&1; then
    if command -v apt-get >/dev/null 2>&1; then
      $SUDO apt-get update -y
      $SUDO apt-get install -y docker.io docker-compose-v2 || $SUDO apt-get install -y docker.io docker-compose
    elif command -v dnf >/dev/null 2>&1; then
      $SUDO dnf install -y docker docker-compose || $SUDO dnf install -y docker
    elif command -v yum >/dev/null 2>&1; then
      $SUDO yum install -y docker docker-compose || $SUDO yum install -y docker
    elif command -v pacman >/dev/null 2>&1; then
      $SUDO pacman -Sy --noconfirm docker docker-compose
    else
      die "无法自动安装 Docker：未识别包管理器（apt/dnf/yum/pacman）。请手动安装 Docker 后重跑。"
    fi
  fi

  # 启动 Docker 守护进程
  if command -v systemctl >/dev/null 2>&1; then
    $SUDO systemctl enable --now docker >/dev/null 2>&1 || true
  elif command -v service >/dev/null 2>&1; then
    $SUDO service docker start >/dev/null 2>&1 || true
  fi

  # 若当前非 root 用户没有 docker socket 权限，则安装后加入 docker 组并通过 sudo 执行本次部署
  if [ "$(id -u)" -ne 0 ] && ! docker info >/dev/null 2>&1; then
    $SUDO groupadd -f docker || true
    $SUDO usermod -aG docker "$USER" 2>/dev/null || true
    warn "已将当前用户加入 docker 组（下次登录生效），本次部署将继续使用 sudo docker 执行"
  fi
}

if [ "${SKIP_INSTALL_DOCKER:-0}" != "1" ]; then
  install_docker
fi
command -v docker >/dev/null 2>&1 || die "Docker 未安装成功，请手动安装 Docker 后重跑。"

# 非 root 无权限访问 socket 时自动加 sudo
if ! docker info >/dev/null 2>&1 && [ "$(id -u)" -ne 0 ] && [ -n "$SUDO" ]; then
  DOCKER="$SUDO docker"
else
  DOCKER="docker"
fi
$DOCKER info >/dev/null 2>&1 || die "Docker 守护进程未运行或无权限，请先启动 Docker（如 sudo systemctl start docker）"

if $DOCKER compose version >/dev/null 2>&1; then
  COMPOSE="$DOCKER compose"
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE="docker-compose"
  [ "$DOCKER" = "sudo docker" ] && COMPOSE="sudo docker-compose"
else
  log "安装 Docker Compose 插件..."
  if command -v apt-get >/dev/null 2>&1; then
    $SUDO apt-get update -y && ($SUDO apt-get install -y docker-compose-v2 || $SUDO apt-get install -y docker-compose-plugin || $SUDO apt-get install -y docker-compose)
  elif command -v dnf >/dev/null 2>&1; then
    $SUDO dnf install -y docker-compose-plugin || $SUDO dnf install -y docker-compose
  elif command -v yum >/dev/null 2>&1; then
    $SUDO yum install -y docker-compose-plugin || $SUDO yum install -y docker-compose
  fi
  if $DOCKER compose version >/dev/null 2>&1; then
    COMPOSE="$DOCKER compose"
  elif command -v docker-compose >/dev/null 2>&1; then
    COMPOSE="$([ "$DOCKER" = "sudo docker" ] && echo 'sudo docker-compose' || echo 'docker-compose')"
  else
    # 下载 compose 独立二进制到 CLI 插件目录
    ARCH="$(uname -m)"; case "$ARCH" in x86_64) CARCH="x86_64";; aarch64|arm64) CARCH="aarch64";; *) die "不支持的架构 $ARCH";; esac
    PLUGIN_DIR="$($SUDO sh -c 'echo /usr/local/lib/docker/cli-plugins')"
    $SUDO mkdir -p "$PLUGIN_DIR"
    $SUDO curl -fSL "https://github.com/docker/compose/releases/download/v2.29.7/docker-compose-linux-${CARCH}" -o "$PLUGIN_DIR/docker-compose"
    $SUDO chmod +x "$PLUGIN_DIR/docker-compose"
    COMPOSE="$DOCKER compose"
  fi
fi
log "使用 Docker Compose：$COMPOSE"

# ---------- 3. 随机密钥与端口配置（.env 持久化，重跑保留原密码） ----------
rand_hex() {
  if command -v openssl >/dev/null 2>&1; then openssl rand -hex "$1"; else head -c "$1" /dev/urandom | od -An -tx1 | tr -d ' \n'; fi
}
rand_b64() {
  if command -v openssl >/dev/null 2>&1; then openssl rand -base64 "$1" | tr -d '\n'; else head -c "$1" /dev/urandom | base64 | tr -d '\n'; fi
}

if [ ! -f .env ]; then
  cat > .env <<EOF
VULN_PG_PASSWORD=$(rand_hex 16)
VULN_LICENSE_AES_KEY=$(rand_b64 32)
VULN_UPDATE_HMAC_KEY=$(rand_hex 24)
EOF
  chmod 600 .env
  log "已生成随机数据库密码与密钥并写入 .env（权限 600）"
fi

# 确保新增键存在（兼容老 .env）
grep -q '^VULN_PG_PASSWORD=' .env || echo "VULN_PG_PASSWORD=$(rand_hex 16)" >> .env
grep -q '^VULN_LICENSE_AES_KEY=' .env || echo "VULN_LICENSE_AES_KEY=$(rand_b64 32)" >> .env
grep -q '^VULN_UPDATE_HMAC_KEY=' .env || echo "VULN_UPDATE_HMAC_KEY=$(rand_hex 24)" >> .env

is_port_busy() {
  local p="$1"
  if command -v ss >/dev/null 2>&1; then ss -ltn 2>/dev/null | awk '{print $4}' | grep -qE ":${p}\$"; return $?; fi
  (echo > "/dev/tcp/127.0.0.1/${p}") >/dev/null 2>&1
}

if ! grep -q '^HTTP_PORT=' .env; then
  WANT_PORT="${HTTP_PORT:-8080}"
  PORT="$WANT_PORT"
  while is_port_busy "$PORT"; do PORT=$((PORT + 1)); done
  echo "HTTP_PORT=$PORT" >> .env
  [ "$PORT" != "$WANT_PORT" ] && warn "端口 $WANT_PORT 已被占用，自动改用端口 $PORT"
else
  HTTP_PORT="$(grep '^HTTP_PORT=' .env | head -1 | cut -d= -f2 | tr -d '\"'"'"' ')"
  PORT="${HTTP_PORT:-8080}"
fi
HTTP_PORT="$PORT"

# ---------- 4. 生成自包含 docker-compose 文件（不暴露数据库端口到宿主机，安全隔离） ----------
cat > docker-compose.buque.yml <<EOF
services:
  postgres:
    image: postgres:16-alpine
    container_name: buque-postgres
    restart: unless-stopped
    environment:
      POSTGRES_DB: vuln_mgmt
      POSTGRES_USER: vuln
      POSTGRES_PASSWORD: \${VULN_PG_PASSWORD}
      PGDATA: /var/lib/postgresql/data/pgdata
    volumes:
      - ./data/postgres:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U vuln -d vuln_mgmt"]
      interval: 5s
      timeout: 5s
      retries: 24

  app:
    build:
      context: .
      dockerfile: Dockerfile
    image: buque:custom-latest
    container_name: buque-app
    restart: unless-stopped
    depends_on:
      postgres:
        condition: service_healthy
    ports:
      - "\${HTTP_PORT}:8080"
    environment:
      SPRING_PROFILES_ACTIVE: test
      TZ: Asia/Shanghai
      VULN_PG_HOST: postgres
      VULN_PG_PORT: "5432"
      VULN_PG_DB: vuln_mgmt
      VULN_PG_USER: vuln
      VULN_PG_PASSWORD: \${VULN_PG_PASSWORD}
      VULN_UI_URL: http://127.0.0.1:${HTTP_PORT}
      VULN_UI_STATIC_DIR: /app/frontend
      VULN_STORAGE_DIR: /app/data/uploads
      PYTHON_BIN: /usr/bin/python3
      VULN_LICENSE_AES_KEY: \${VULN_LICENSE_AES_KEY}
      VULN_UPDATE_HMAC_KEY: \${VULN_UPDATE_HMAC_KEY}
      JAVA_TOOL_OPTIONS: "-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai -Xms512m -Xmx1536m"
    volumes:
      - ./data/uploads:/app/data/uploads

  sonarqube:
    image: sonarqube:community
    container_name: buque-sonarqube
    restart: unless-stopped
    profiles: ["sonarqube"]
    ports:
      - "9000:9000"
    environment:
      SONAR_ES_BOOTSTRAP_CHECKS_DISABLE: "true"
    volumes:
      - ./data/sonarqube:/opt/sonarqube/data
      - ./data/sonarqube-logs:/opt/sonarqube/logs
      - ./data/sonarqube-extensions:/opt/sonarqube/extensions
EOF

# ---------- 5. 构建并启动 ----------
mkdir -p data/uploads
COMPOSE_ARGS=(-f docker-compose.buque.yml --env-file .env)
if [ "${WITH_SONARQUBE:-0}" = "1" ]; then
  COMPOSE_ARGS+=(--profile sonarqube)
  log "已开启 SonarQube 服务（端口 9000）"
fi

log "开始构建并启动整个项目（首次需下载 Maven/npm 依赖并构建，可能需要几分钟）..."
$COMPOSE "${COMPOSE_ARGS[@]}" up -d --build

# ---------- 6. 等待应用健康检查通过 ----------
log "等待后端健康检查就绪（http://127.0.0.1:${HTTP_PORT}/actuator/health）..."
READY=0
for i in $(seq 1 80); do
  if curl -fsS --max-time 3 "http://127.0.0.1:${HTTP_PORT}/actuator/health" >/dev/null 2>&1; then
    READY=1
    break
  fi
  # 若容器已异常退出，立即打印日志并退出
  if ! $DOCKER ps --format '{{.Names}}' | grep -qx 'buque-app'; then
    warn "buque-app 容器未在运行，最近日志如下："
    $COMPOSE "${COMPOSE_ARGS[@]}" logs --tail=80 app || true
    die "应用容器启动失败，请根据上方日志排查"
  fi
  sleep 3
done

if [ "$READY" != "1" ]; then
  warn "等待健康检查超时，最近应用日志如下："
  $COMPOSE "${COMPOSE_ARGS[@]}" logs --tail=100 app || true
  die "应用未在预期时间内就绪，请执行 '$COMPOSE -f docker-compose.buque.yml logs -f app' 查看详细日志"
fi
log "应用健康检查通过！"

# ---------- 7. 初始化 admin 用户密码为 Admin@2026（仅首次初始化或显式指定时重置） ----------
run_psql() {
  $DOCKER exec -i buque-postgres psql -U vuln -d vuln_mgmt -v ON_ERROR_STOP=1 "$@"
}

ADMIN_EXISTS="$(echo "SELECT count(*) FROM sys_user WHERE username='admin';" | run_psql -At 2>/dev/null || echo 0)"
if [ "$ADMIN_EXISTS" = "0" ]; then
  warn "未检测到 admin 用户，打印应用日志排查"
  $COMPOSE "${COMPOSE_ARGS[@]}" logs --tail=60 app || true
  die "admin 用户不存在，初始化失败"
fi

PWD_JUST_SET=0
if [ ! -f .admin-initialized ] || [ "${RESET_ADMIN:-0}" = "1" ]; then
  log "初始化 admin 登录密码为 ${ADMIN_INIT_PASSWORD} ..."
  run_psql <<'SQL'
CREATE EXTENSION IF NOT EXISTS pgcrypto;
UPDATE sys_user
SET password_hash = crypt('Admin@2026', gen_salt('bf', 10)),
    must_change_password = false,
    password_changed_at = NOW(),
    updated_at = NOW()
WHERE username = 'admin';
SQL
  touch .admin-initialized
  chmod 600 .admin-initialized
  PWD_JUST_SET=1
fi

# ---------- 8. 自检登录接口 ----------
LOGIN_OK=0
if curl -fsS --max-time 10 -X POST "http://127.0.0.1:${HTTP_PORT}/api/v1/auth/login" \
  -H 'Content-Type: application/json' -H 'X-Forwarded-For: 127.0.0.1' \
  -d "{\"username\":\"admin\",\"password\":\"${ADMIN_INIT_PASSWORD}\"}" 2>/dev/null | grep -q '"token"'; then
  LOGIN_OK=1
fi

LAN_IP="$(hostname -I 2>/dev/null | awk '{print $1}')"
[ -z "$LAN_IP" ] && LAN_IP="127.0.0.1"

echo ""
echo "============================================================"
echo "  BuQue（补阙）部署成功！"
echo "============================================================"
echo "  访问地址   : http://${LAN_IP}:${HTTP_PORT}  (本机: http://127.0.0.1:${HTTP_PORT})"
echo "  管理员账号 : admin"
if [ "$LOGIN_OK" = "1" ]; then
  echo "  当前密码   : ${ADMIN_INIT_PASSWORD}（登录自检已通过）"
elif [ "$PWD_JUST_SET" = "1" ]; then
  echo "  初始密码   : ${ADMIN_INIT_PASSWORD}（数据库已写入，请稍后重试登录）"
else
  echo "  密码说明   : 非首次部署，已保留现有 admin 密码（可用 RESET_ADMIN=1 bash deploy.sh 强制重置为 ${ADMIN_INIT_PASSWORD}）"
fi
echo "------------------------------------------------------------"
echo "  常用运维命令（在 ${PROJECT_DIR} 下执行）："
echo "  查看应用日志 : $COMPOSE -f docker-compose.buque.yml logs -f app"
echo "  重启应用     : $COMPOSE -f docker-compose.buque.yml restart app"
echo "  停止全部服务 : $COMPOSE -f docker-compose.buque.yml down"
echo "  强制重置密码 : RESET_ADMIN=1 bash deploy.sh"
echo "============================================================"
