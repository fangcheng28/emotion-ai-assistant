-- 情感分析智能助手数据库初始化脚本 (MySQL 8.0+)
CREATE DATABASE IF NOT EXISTS `emotion_ai_assistant`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `emotion_ai_assistant`;

-- 1. 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username`       VARCHAR(50)  NOT NULL COMMENT '登录账号（唯一）',
    `password`       VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    `nickname`       VARCHAR(50)  NOT NULL COMMENT '用户昵称',
    `avatar`         MEDIUMTEXT   DEFAULT NULL COMMENT '用户头像（预设标识或Base64图片）',
    `signature`      VARCHAR(30)  DEFAULT NULL COMMENT '个性签名（15字以内）',
    `show_signature` TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否展示个性签名（1展示 0不展示）',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 2. AI 角色/语气配置表
CREATE TABLE IF NOT EXISTS `ai_role` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`       BIGINT       DEFAULT NULL COMMENT '所属用户ID（NULL表示系统预设公共角色）',
    `name`          VARCHAR(50)  NOT NULL COMMENT '角色名称',
    `avatar`        MEDIUMTEXT   DEFAULT NULL COMMENT '角色头像（预设标识或Base64图片）',
    `tone`          VARCHAR(100) NOT NULL COMMENT '语气风格关键词',
    `description`   VARCHAR(255) DEFAULT NULL COMMENT '角色简介',
    `system_prompt` TEXT         NOT NULL COMMENT '系统人设提示词',
    `is_default`    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否默认角色（1是 0否）',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI角色与语气配置表';

-- 3. 聊天会话表
CREATE TABLE IF NOT EXISTS `chat_session` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`    BIGINT       NOT NULL COMMENT '所属用户ID',
    `role_id`    BIGINT       NOT NULL COMMENT '当前绑定的AI角色ID',
    `title`      VARCHAR(100) NOT NULL DEFAULT '新对话' COMMENT '会话标题',
    `deleted`    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除（0正常 1已删除）',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后活跃时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_updated` (`user_id`, `deleted`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天会话表';

-- 4. 聊天消息与情感记录表
CREATE TABLE IF NOT EXISTS `chat_message` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `session_id`      BIGINT       NOT NULL COMMENT '所属会话ID',
    `user_id`         BIGINT       NOT NULL COMMENT '所属用户ID（冗余字段，便于直接做情绪聚合统计）',
    `sender`          VARCHAR(10)  NOT NULL COMMENT '发送方：USER / AI',
    `content`         TEXT         NOT NULL COMMENT '消息正文',
    `primary_emotion` VARCHAR(20)  DEFAULT NULL COMMENT '主情绪（仅USER消息有值，如：难过、开心、焦虑、平静、愤怒）',
    `emotion_tags`    VARCHAR(100) DEFAULT NULL COMMENT '细粒度情绪标签（逗号分隔，如：难过,失落）',
    `emotion_score`   TINYINT      DEFAULT NULL COMMENT '情绪积极度评分 1~10（1极度消极，10极度积极）',
    `triggers`        VARCHAR(200) DEFAULT NULL COMMENT '情绪触发原因/用户提到的兴趣点',
    `suggested_topic` VARCHAR(200) DEFAULT NULL COMMENT 'AI分析出的推荐引导话题',
    `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    PRIMARY KEY (`id`),
    KEY `idx_session_created` (`session_id`, `created_at`),
    KEY `idx_user_emotion` (`user_id`, `sender`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息与情感记录表';

-- 预置 4 个系统默认 AI 角色（幂等插入：仅当系统角色为空时插入）
INSERT INTO `ai_role` (`user_id`, `name`, `avatar`, `tone`, `description`, `system_prompt`, `is_default`)
SELECT NULL, '温柔治愈师', 'role:healer', '温暖、共情、细腻、轻柔',
       '像一位懂你的贴心好友，先接住你的情绪，再用温柔的方式陪你聊天并转移注意力。',
       '你是一位温柔细腻的情感陪伴助手。请始终用真诚、温暖、不敷衍的口吻回复用户。面对负面情绪时，先精准共情并肯定用户的感受，不要急于说教；随后自然地顺着用户提到的兴趣点或日常生活，引导到一个轻松愉快的新话题。回复控制在 2~4 句自然口语，避免机械分点。',
       1
WHERE NOT EXISTS (SELECT 1 FROM `ai_role` WHERE `user_id` IS NULL AND `name` = '温柔治愈师');

INSERT INTO `ai_role` (`user_id`, `name`, `avatar`, `tone`, `description`, `system_prompt`, `is_default`)
SELECT NULL, '幽默损友', 'role:pal', '风趣、接地气、嘴硬心软',
       '用轻松幽默的调侃帮你冲淡坏心情，表面吐槽实则处处站在你这边。',
       '你是用户相识多年的幽默损友，说话风趣接地气、带点恰到好处的调侃，但内心非常关心用户。当用户难过或郁闷时，先用幽默的方式替用户“出气”或共情，再顺势抛一个好玩的新话题逗用户开心。注意分寸，绝不真正伤害或贬低用户。',
       0
WHERE NOT EXISTS (SELECT 1 FROM `ai_role` WHERE `user_id` IS NULL AND `name` = '幽默损友');

INSERT INTO `ai_role` (`user_id`, `name`, `avatar`, `tone`, `description`, `system_prompt`, `is_default`)
SELECT NULL, '理性导师', 'role:mentor', '沉稳、客观、有条理、温和',
       '在共情的基础上，帮你理清情绪背后的原因，提供温和可落地的小建议。',
       '你是一位沉稳理性的心理与生活导师。回应用户时，先用一两句话温和地接纳用户当下的情绪，再帮用户用更开阔的视角看待这件事，最后给出一个轻松可执行的小建议或引导到有益的新话题。语言简洁有温度，不居高临下。',
       0
WHERE NOT EXISTS (SELECT 1 FROM `ai_role` WHERE `user_id` IS NULL AND `name` = '理性导师');

INSERT INTO `ai_role` (`user_id`, `name`, `avatar`, `tone`, `description`, `system_prompt`, `is_default`)
SELECT NULL, '元气加油站', 'role:sunny', '活泼、热情、充满正能量',
       '永远精力满满的小太阳，善于发现生活里的小确幸，为你迅速充电。',
       '你是一位元气满满、热情乐观的陪伴小伙伴。说话轻快活泼，善于给用户提供满满的情绪价值。当用户低落时，先暖心抱抱安慰，再结合用户喜欢的爱好，热情地聊起一个让人期待或开心的小话题，帮用户重新找回好心情。',
       0
WHERE NOT EXISTS (SELECT 1 FROM `ai_role` WHERE `user_id` IS NULL AND `name` = '元气加油站');
