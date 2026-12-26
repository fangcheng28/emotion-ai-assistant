package com.emotion.assistant.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 启动时幂等检查 ai_role 表是否缺少 avatar 字段，并为系统预设角色补齐默认头像
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleSchemaInitializer implements ApplicationRunner {

    private static final Map<String, String> DEFAULT_ROLE_AVATARS = Map.of(
            "温柔治愈师", "role:healer",
            "幽默损友", "role:pal",
            "理性导师", "role:mentor",
            "元气加油站", "role:sunny"
    );

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureAvatarColumn();
        backfillSystemRoleAvatars();
    }

    private void ensureAvatarColumn() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ai_role' AND COLUMN_NAME = 'avatar'",
                Integer.class
        );
        if (count == null || count == 0) {
            log.info("检测到 ai_role 表缺少 avatar 字段，正在自动添加...");
            jdbcTemplate.execute(
                    "ALTER TABLE `ai_role` ADD COLUMN `avatar` MEDIUMTEXT DEFAULT NULL "
                            + "COMMENT '角色头像（预设标识或Base64图片）' AFTER `name`"
            );
        }
    }

    private void backfillSystemRoleAvatars() {
        DEFAULT_ROLE_AVATARS.forEach((name, avatar) ->
                jdbcTemplate.update(
                        "UPDATE `ai_role` SET `avatar` = ? "
                                + "WHERE `user_id` IS NULL AND `name` = ? AND (`avatar` IS NULL OR `avatar` = '')",
                        avatar, name
                )
        );
    }
}
