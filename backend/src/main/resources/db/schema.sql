-- 创建数据库
CREATE DATABASE IF NOT EXISTS movie_recommend CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE movie_recommend;

-- 用户表（字段需与实体 com.movie.entity.User 一致）
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT 'USER普通用户 ADMIN管理员 EDITOR片库/策略维护 PROFESSIONAL专业电影人',
    email VARCHAR(100),
    avatar VARCHAR(255),
    nickname VARCHAR(50) DEFAULT NULL COMMENT '论坛昵称',
    gender VARCHAR(20) DEFAULT 'SECRET' COMMENT '性别：SECRET保密 MALE男 FEMALE女 OTHER其他',
    birthday DATE DEFAULT NULL COMMENT '生日',
    phone VARCHAR(30) DEFAULT NULL COMMENT '手机号',
    location VARCHAR(100) DEFAULT NULL COMMENT '所在地区',
    bio VARCHAR(500) DEFAULT NULL COMMENT '个人简介',
    signature VARCHAR(120) DEFAULT NULL COMMENT '论坛签名',
    website VARCHAR(255) DEFAULT NULL COMMENT '个人网站',
    occupation VARCHAR(100) DEFAULT NULL COMMENT '职业身份',
    last_login_time DATETIME DEFAULT NULL COMMENT '最近登录时间',
    preference_tags VARCHAR(255) DEFAULT NULL COMMENT '偏好标签，逗号分隔',
    critic_status TINYINT DEFAULT 0 COMMENT '影评人认证状态：0未申请 1审核中 2通过 3拒绝',
    critic_apply_reason VARCHAR(500) DEFAULT NULL COMMENT '影评人认证申请理由',
    is_deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 电影信息表
CREATE TABLE `movie_info` (
                              `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                              `title` VARCHAR(255) NOT NULL COMMENT '电影标题',
                              `director` VARCHAR(255) DEFAULT NULL COMMENT '导演',
                              `actors` TEXT DEFAULT NULL COMMENT '主演列表（建议存JSON字符串或逗号分隔）',
                              `score` DECIMAL(3, 1) DEFAULT 0.0 COMMENT '评分（3.1表示最高99.9，符合逻辑）',
                              `poster_url` VARCHAR(512) DEFAULT NULL COMMENT '海报图片链接',
                              `description` TEXT DEFAULT NULL COMMENT '剧情简介',
                              `year` INT(4) DEFAULT NULL COMMENT '上映年份',
                              `country` VARCHAR(100) DEFAULT NULL COMMENT '制片国家/地区',
                              `duration` INT DEFAULT NULL COMMENT '片长(分钟)',
                              `genre` VARCHAR(255) DEFAULT NULL COMMENT '电影分类（如：动作,科幻）',
                              `is_deleted` TINYINT(1) DEFAULT 0 COMMENT '逻辑删除(0正常,1删除)',
                              `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                              `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                              PRIMARY KEY (`id`),
    -- 索引优化
                              INDEX `idx_title` (`title`), -- 方便按标题搜索
                              INDEX `idx_year_score` (`year`, `score`) -- 方便按年份和评分筛选
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='电影信息表';
-- 电影分类表
CREATE TABLE IF NOT EXISTS movie_category (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    movie_id BIGINT NOT NULL,
    category_name VARCHAR(50) NOT NULL,
    FOREIGN KEY (movie_id) REFERENCES movie_info(id) ON DELETE CASCADE
);

-- 用户观影历史表
CREATE TABLE IF NOT EXISTS user_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    movie_id BIGINT NOT NULL,
    watch_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rating INT,
    comment TEXT,
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE,
    FOREIGN KEY (movie_id) REFERENCES movie_info(id) ON DELETE CASCADE
);

-- 用户收藏表
CREATE TABLE IF NOT EXISTS user_favorite (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    movie_id BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE,
    FOREIGN KEY (movie_id) REFERENCES movie_info(id) ON DELETE CASCADE,
    UNIQUE KEY uk_user_movie (user_id, movie_id)
);

-- 推荐策略表
CREATE TABLE IF NOT EXISTS recommend_strategy (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    min_score DOUBLE DEFAULT 8.0,
    year_preference VARCHAR(50) DEFAULT 'all',
    genre_preference VARCHAR(50) DEFAULT 'all',
    status TINYINT DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- AI对话记录表
CREATE TABLE IF NOT EXISTS chat_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    session_id VARCHAR(100) NOT NULL,
    user_message TEXT NOT NULL,
    ai_response TEXT,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE
);

-- 插入默认推荐策略
INSERT INTO recommend_strategy (id, name, min_score, year_preference, genre_preference)
VALUES (1, '默认策略', 8.0, 'all', 'all')
ON DUPLICATE KEY UPDATE min_score = 8.0, year_preference = 'all', genre_preference = 'all';

-- 若你已有旧库缺少列，请先执行：
-- ALTER TABLE sys_user ADD COLUMN preference_tags VARCHAR(255) DEFAULT NULL;
-- ALTER TABLE sys_user ADD COLUMN is_deleted TINYINT(1) NOT NULL DEFAULT 0;

-- 管理员 / 编辑 / 专业电影人（BCrypt；明文密码分别为 admin123、editor123、pro123）
INSERT INTO sys_user (username, password, role, email, is_deleted)
VALUES ('admin', '$2b$12$YC8zTmny7Ea/ia6NSR./kuv4WxklVeFXOLjb54P2YqXWhzdS970Dq', 'ADMIN', 'admin@movie.com', 0)
ON DUPLICATE KEY UPDATE password = VALUES(password), role = VALUES(role), is_deleted = 0;

INSERT INTO sys_user (username, password, role, email, is_deleted)
VALUES ('editor', '$2b$12$Vupqj80RmpvGCBzpdNZb8u56hYbUPFrA5YmWhtVRvBRjrPsIz/y1m', 'EDITOR', 'editor@movie.com', 0)
ON DUPLICATE KEY UPDATE password = VALUES(password), role = VALUES(role), is_deleted = 0;

INSERT INTO sys_user (username, password, role, email, is_deleted)
VALUES ('filmpro', '$2b$12$P25VxFpKgmQxZqG47g/5OOHPWpr/sI32RAi1JxmRk71RpZNDQ7DCO', 'PROFESSIONAL', 'pro@movie.com', 0)
ON DUPLICATE KEY UPDATE password = VALUES(password), role = VALUES(role), is_deleted = 0;

-- 示例影片（主键冲突时更新元数据，便于重复执行脚本）
INSERT INTO movie_info (id, title, director, actors, score, poster_url, description, year, country, duration, genre, is_deleted) VALUES
(1, '星际穿越', '克里斯托弗·诺兰', '马修·麦康纳, 安妮·海瑟薇, 杰西卡·查斯坦', 9.4, 'https://picsum.photos/seed/interstellar/400/560', '在资源枯竭的近未来，一组宇航员穿越虫洞，为人类寻找新的家园。', 2014, '美国', 169, '科幻,冒险', 0),
(2, '千与千寻', '宫崎骏', '柊瑠美, 入野自由, 夏木真理', 9.4, 'https://picsum.photos/seed/spirited/400/560', '少女千寻意外来到神灵异世界，为救父母经历成长与勇气的旅程。', 2001, '日本', 125, '动画,奇幻', 0),
(3, '盗梦空间', '克里斯托弗·诺兰', '莱昂纳多·迪卡普里奥, 约瑟夫·高登-莱维特', 9.3, 'https://picsum.photos/seed/inception/400/560', '造梦师团队潜入他人梦境，试图完成一次几乎不可能的意识植入。', 2010, '美国', 148, '科幻,悬疑', 0),
(4, '肖申克的救赎', '弗兰克·德拉邦特', '蒂姆·罗宾斯, 摩根·弗里曼', 9.7, 'https://picsum.photos/seed/shawshank/400/560', '银行家安迪在肖申克监狱中的希望、友谊与自我救赎。', 1994, '美国', 142, '剧情', 0),
(5, '霸王别姬', '陈凯歌', '张国荣, 张丰毅, 巩俐', 9.6, 'https://picsum.photos/seed/farewell/400/560', '两位京剧伶人跨越半个世纪的悲欢离合，折射时代变迁。', 1993, '中国大陆', 171, '剧情,爱情', 0),
(6, '阿凡达：水之道', '詹姆斯·卡梅隆', '萨姆·沃辛顿, 佐伊·索尔达娜', 8.8, 'https://picsum.photos/seed/avatar2/400/560', '杰克一家在潘多拉海洋部落中的生存与守护之战。', 2022, '美国', 192, '科幻,冒险', 0),
(7, '流浪地球2', '郭帆', '吴京, 刘德华, 李雪健', 8.7, 'https://picsum.photos/seed/wandering2/400/560', '太阳危机前夕，人类为延续文明在月球与地球上并行推进的宏大计划。', 2023, '中国大陆', 173, '科幻', 0),
(8, '奥本海默', '克里斯托弗·诺兰', '基里安·墨菲, 小罗伯特·唐尼', 8.9, 'https://picsum.photos/seed/oppenheimer/400/560', '原子弹之父奥本海默在科学与政治夹缝中的命运。', 2023, '美国', 180, '剧情,传记', 0)
ON DUPLICATE KEY UPDATE
    title = VALUES(title), director = VALUES(director), actors = VALUES(actors), score = VALUES(score),
    poster_url = VALUES(poster_url), description = VALUES(description), year = VALUES(year),
    country = VALUES(country), duration = VALUES(duration), genre = VALUES(genre), is_deleted = 0;

-- 示例短评（固定主键便于重复执行；需存在 id=1 的管理员用户）
INSERT IGNORE INTO user_history (id, user_id, movie_id, rating, comment, watch_time) VALUES
(900001, 1, 1, 10, '配乐与宇宙尺度太震撼，值得多刷。', NOW()),
(900002, 1, 4, 9, '希望与自由的经典叙事，结尾依然泪目。', NOW());

-- 专业电影人示例短评（依赖已插入的 filmpro 用户）
INSERT INTO user_history (id, user_id, movie_id, rating, comment, watch_time)
SELECT 900003, u.id, 2, 9, '从声画节奏看，这部在情绪递进上非常克制而有张力。', NOW()
FROM sys_user u WHERE u.username = 'filmpro' LIMIT 1
ON DUPLICATE KEY UPDATE
    user_id = VALUES(user_id), movie_id = VALUES(movie_id), rating = VALUES(rating),
    comment = VALUES(comment), watch_time = VALUES(watch_time);

-- 已有数据库升级（手工执行一次即可）：
-- ALTER TABLE sys_user MODIFY COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER'
--   COMMENT 'USER普通用户 ADMIN管理员 EDITOR片库/策略维护 PROFESSIONAL专业电影人';
-- UPDATE sys_user SET role = 'USER' WHERE role IS NULL OR role = '';
-- -- 将某账号设为专业电影人：
-- UPDATE sys_user SET role = 'PROFESSIONAL' WHERE username = '你的用户名';
