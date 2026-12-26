package com.vuln.platform.config;

import com.vuln.platform.domain.AdapterScript;
import com.vuln.platform.repository.AdapterScriptRepository;
import java.time.OffsetDateTime;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 启动时初始化内置 Python 适配器脚本模板（若不存在则插入，不覆盖用户修改） */
@Component
public class AdapterScriptInitializer implements ApplicationRunner {
   private final AdapterScriptRepository scriptRepository;

   public AdapterScriptInitializer(AdapterScriptRepository scriptRepository) {
      this.scriptRepository = scriptRepository;
   }

   private static final String MOAN_TEMPLATE = """
# 默安雳鉴 IAST 漏洞拉取脚本模板
# 协议说明：
#   pull(config: dict) -> list[dict]      返回漏洞列表（每项 dict 含 key/message/severity 等字段）
#   test_connection(config: dict) -> bool 可选，连通性测试函数
# config 可用键（来自工具实例 authConfig 与 baseUrl）：
#   baseUrl、token、tokenHeader、tokenPrefix、username、password、loginPath、listPath、
#   pageParam、sizeParam、pageSize、maxPages、recordsPath、verifySsl、sourceTypeCode
import json
import ssl
import urllib.request
import urllib.parse

# ===== 按实际默安 IAST 版本调整以下默认参数（也可在实例 authConfig 中覆盖） =====
DEFAULT_LOGIN_PATH = "/api/v1/auth/login"      # 账号密码登录接口（用 token 认证时忽略）
DEFAULT_LIST_PATH = "/api/v1/vulnerabilities"  # 漏洞列表接口路径，按默安 OpenAPI 文档修改
DEFAULT_TOKEN_HEADER = "Authorization"         # token 请求头名（如要求自定义头可改）
DEFAULT_TOKEN_PREFIX = ""                      # token 前缀，需要 "Bearer " 时在此改
DEFAULT_RECORDS_PATH = "data.list"             # 列表所在路径，留空字符串自动识别

def _http_json(url, method="GET", headers=None, payload=None, verify_ssl=True):
    ctx = None if verify_ssl else ssl._create_unverified_context()
    hdrs = {"Accept": "application/json"}
    if headers:
        for k, v in headers.items():
            if v is not None:
                hdrs[str(k)] = str(v)
    data = None
    if payload is not None:
        data = json.dumps(payload).encode("utf-8")
        hdrs["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=hdrs, method=method)
    with urllib.request.urlopen(req, timeout=30, context=ctx) as resp:
        text = resp.read().decode("utf-8", "replace")
        return json.loads(text) if text.strip() else {}

def _get_path(obj, path):
    if not path:
        return obj
    cur = obj
    for p in str(path).split("."):
        if isinstance(cur, dict):
            cur = cur.get(p)
        elif isinstance(cur, list) and p.isdigit():
            idx = int(p)
            cur = cur[idx] if idx < len(cur) else None
        else:
            return None
    return cur

def _extract_token(data):
    if isinstance(data, dict):
        for k in ("token", "access_token", "accessToken"):
            v = data.get(k)
            if isinstance(v, str) and v:
                return v
        for k in ("data", "result"):
            t = _extract_token(data.get(k))
            if t:
                return t
    return None

def _auth_headers(config):
    base = (config.get("baseUrl") or "").rstrip("/")
    token = str(config.get("token") or "").strip()
    if not token and config.get("username"):
        login_path = config.get("loginPath") or DEFAULT_LOGIN_PATH
        print("[moan-iast] 使用账号密码登录: " + base + login_path)
        res = _http_json(base + login_path, "POST", payload={"username": config["username"], "password": config.get("password", "")}, verify_ssl=config.get("verifySsl", True))
        token = _extract_token(res) or ""
    name = config.get("tokenHeader") or DEFAULT_TOKEN_HEADER
    prefix = config.get("tokenPrefix")
    if prefix is None:
        prefix = DEFAULT_TOKEN_PREFIX
    return {name: prefix + token} if token else {}

def _sev(v):
    s = str(v or "").strip().upper()
    m = {"CRITICAL": "CRITICAL", "严重": "CRITICAL", "FATAL": "CRITICAL",
         "HIGH": "HIGH", "高危": "HIGH", "高": "HIGH", "MAJOR": "HIGH",
         "MEDIUM": "MEDIUM", "中危": "MEDIUM", "中": "MEDIUM",
         "LOW": "LOW", "低危": "LOW", "低": "LOW", "INFO": "LOW", "提示": "LOW", "INFORMATIONAL": "LOW"}
    return m.get(s, "MEDIUM")

def test_connection(config):
    base = (config.get("baseUrl") or "").rstrip("/")
    if not base:
        raise ValueError("请填写工具实例 Base URL（默安 IAST 平台地址）")
    headers = _auth_headers(config)
    path = config.get("listPath") or DEFAULT_LIST_PATH
    sep = "&" if "?" in path else "?"
    url = base + path + sep + urllib.parse.urlencode({"page": 1, "size": 1})
    _http_json(url, headers=headers, verify_ssl=config.get("verifySsl", True))
    return True

def pull(config):
    base = (config.get("baseUrl") or "").rstrip("/")
    if not base:
        raise ValueError("请填写 baseUrl（默安 IAST 平台地址）")
    headers = _auth_headers(config)
    path = config.get("listPath") or DEFAULT_LIST_PATH
    page_param = config.get("pageParam") or "page"
    size_param = config.get("sizeParam") or "size"
    page_size = int(config.get("pageSize") or 50)
    max_pages = int(config.get("maxPages") or 20)
    records_path = config.get("recordsPath")
    if records_path is None:
        records_path = DEFAULT_RECORDS_PATH
    verify = config.get("verifySsl", True)
    out = []
    for page in range(1, max_pages + 1):
        qs = urllib.parse.urlencode({page_param: page, size_param: page_size})
        sep = "&" if "?" in path else "?"
        url = base + path + sep + qs
        print("[moan-iast] 拉取第 " + str(page) + " 页: " + url)
        body = _http_json(url, headers=headers, verify_ssl=verify)
        rows = _get_path(body, records_path) if records_path else None
        if rows is None and isinstance(body, list):
            rows = body
        if rows is None and isinstance(body, dict):
            for k in ("list", "items", "records", "results", "rows"):
                if isinstance(body.get(k), list):
                    rows = body[k]
                    break
        if not isinstance(rows, list) or not rows:
            break
        for r in rows:
            if not isinstance(r, dict):
                continue
            rid = r.get("id") or r.get("vulnId") or r.get("uuid") or r.get("hash")
            title = r.get("title") or r.get("vulnName") or r.get("name") or r.get("vulnerabilityName") or "IAST漏洞"
            sev = _sev(r.get("severity") or r.get("level") or r.get("riskLevel") or r.get("priority"))
            loc = r.get("url") or r.get("requestUrl") or r.get("apiUrl") or r.get("location") or r.get("filePath") or ""
            ln = r.get("line") or r.get("lineNumber")
            if ln:
                loc = str(loc) + ":" + str(ln)
            out.append({
                "key": str(rid) if rid is not None else (str(title) + "@" + str(loc)),
                "message": str(title),
                "severity": sev,
                "rule": str(r.get("ruleId") or r.get("type") or r.get("vulnType") or r.get("cweId") or ""),
                "cveId": r.get("cveId") or "",
                "component": str(loc),
                "type": "VULNERABILITY",
                "sourceTypeCode": config.get("sourceTypeCode") or "IAST",
                "description": r.get("description") or r.get("detail") or "",
                "remediation": r.get("solution") or r.get("fixAdvice") or r.get("remediation") or "",
            })
        if len(rows) < page_size:
            break
    print("[moan-iast] 共拉取到 " + str(len(out)) + " 条漏洞")
    return out
""";

   private static final String GENERIC_TEMPLATE = """
# 通用 Python HTTP 拉取模板（GET / POST 自定义接口）
# 直接在 config 字典中传任意参数；返回 list[dict] 或含 items 的字典。
import json
import urllib.request
import urllib.parse

def pull(config):
    base = (config.get("baseUrl") or "").rstrip("/")
    path = config.get("url") or "/api/vulns"
    url = path if path.startswith("http") else base + path
    method = str(config.get("method") or "GET").upper()
    headers = dict(config.get("headers") or {"Accept": "application/json"})
    body = None
    if method != "GET":
        body = json.dumps(config.get("body") or {}).encode("utf-8")
        headers["Content-Type"] = "application/json"
    print("请求接口: " + method + " " + url)
    req = urllib.request.Request(url, data=body, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=30) as resp:
        raw = json.loads(resp.read().decode("utf-8", "replace"))
    rows = raw if isinstance(raw, list) else (raw.get("list") or raw.get("items") or raw.get("data") or [])
    if isinstance(rows, dict):
        rows = rows.get("list") or rows.get("items") or []
    result = []
    for r in rows:
        if isinstance(r, dict):
            result.append({
                "key": str(r.get("id") or r.get("key") or ""),
                "message": str(r.get("title") or r.get("name") or "漏洞"),
                "severity": str(r.get("severity") or "MEDIUM").upper(),
                "component": str(r.get("url") or r.get("component") or ""),
                "type": "VULNERABILITY"
            })
    return result
""";

   @Override
   public void run(ApplicationArguments args) {
      seed("moan-iast", "默安 IAST 拉取模板", "默安雳鉴 IAST 平台 Python 拉取脚本模板：支持 token / 账号密码登录、分页拉取与严重级别映射。请按实际 OpenAPI 路径调整顶部常量或实例参数。", MOAN_TEMPLATE);
      seed("python-http-generic", "通用 Python HTTP 拉取模板", "最简 Python 标准库 HTTP 拉取模板，适合自行改写对接任意第三方工具接口。", GENERIC_TEMPLATE);
   }

   private void seed(String code, String name, String desc, String content) {
      if (this.scriptRepository.findByCode(code).isPresent()) return;
      try {
         AdapterScript s = new AdapterScript();
         s.setCode(code);
         s.setName(name);
         s.setLanguage("python");
         s.setDescription(desc);
         s.setContent(content);
         s.setBuiltIn(true);
         OffsetDateTime now = OffsetDateTime.now();
         s.setCreatedAt(now);
         s.setUpdatedAt(now);
         this.scriptRepository.save(s);
      } catch (Exception e) {
         // 并发或表未就绪时不阻断启动
      }
   }
}
