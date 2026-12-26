-- 新增适配器脚本库表（存放可复用的 Python 接入脚本）
CREATE TABLE IF NOT EXISTS adapter_script (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(64) NOT NULL UNIQUE,
    name        VARCHAR(128) NOT NULL,
    language    VARCHAR(16) NOT NULL DEFAULT 'python',
    description TEXT,
    content     TEXT NOT NULL,
    built_in    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 预置 Python 脚本适配器工具类型
INSERT INTO tool_type (code, name, adapter_code, source_type_id, created_at)
SELECT 'PYTHON_SCRIPT', 'Python 脚本适配器', 'python-script', NULL, NOW()
WHERE NOT EXISTS (SELECT 1 FROM tool_type WHERE code = 'PYTHON_SCRIPT');
