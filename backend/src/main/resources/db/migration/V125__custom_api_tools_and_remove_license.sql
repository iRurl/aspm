-- 二开：移除产品授权权限项，预置自定义 API 工具类型
DELETE FROM role_menu WHERE menu_code = 'system.config.license';

INSERT INTO tool_type (code, name, adapter_code, source_type_id, created_at)
SELECT 'CUSTOM_API', '自定义 API 接口', 'custom-api', NULL, NOW()
WHERE NOT EXISTS (SELECT 1 FROM tool_type WHERE code = 'CUSTOM_API');
