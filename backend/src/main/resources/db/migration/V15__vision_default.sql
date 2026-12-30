-- 独立于文本默认。未选中的行映射成 NULL，唯一索引保证并发设置也至多一个视觉兜底。
ALTER TABLE ai_model_configs
    ADD COLUMN is_vision_default TINYINT(1) NOT NULL DEFAULT 0 COMMENT '视觉兜底模型' AFTER is_default,
    ADD UNIQUE KEY uk_ai_model_configs_vision_default ((IF(is_vision_default = 1, 1, NULL)));
