package com.emotion.assistant.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时幂等检查 user 表是否缺少个人资料相关字段，缺少时自动补齐
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureColumn("avatar", "ALTER TABLE `user` ADD COLUMN `avatar` MEDIUMTEXT DEFAULT NULL COMMENT '用户头像（预设标识或Base64图片）' AFTER `nickname`");
        ensureColumn("signature", "ALTER TABLE `user` ADD COLUMN `signature` VARCHAR(30) DEFAULT NULL COMMENT '个性签名（15字以内）' AFTER `avatar`");
        ensureColumn("show_signature", "ALTER TABLE `user` ADD COLUMN `show_signature` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否展示个性签名（1展示 0不展示）' AFTER `signature`");
    }

    private void ensureColumn(String columnName, String alterSql) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = ?",
                Integer.class,
                columnName
        );
        if (count == null || count == 0) {
            log.info("检测到 user 表缺少 {} 字段，正在自动添加...", columnName);
            jdbcTemplate.execute(alterSql);
        }
    }
}
