-- 橘子简历 · 数据库初始化脚本
-- 数据库: MySQL 8.0+
-- 字符集: utf8mb4

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================
-- 1. 用户（无外键依赖，最先创建）
-- ============================================================
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(191) NOT NULL,
  `email` varchar(191) NOT NULL,
  `passwordHash` varchar(191) NOT NULL,
  `nickname` varchar(191) DEFAULT NULL,
  `avatar` varchar(191) DEFAULT NULL,
  `theme` varchar(10) NOT NULL DEFAULT 'light',
  `createdAt` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updatedAt` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `User_username_key` (`username`),
  UNIQUE KEY `User_email_key` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 2. 简历（依赖 user）
-- ============================================================
DROP TABLE IF EXISTS `resume`;
CREATE TABLE `resume` (
  `id` varchar(10) NOT NULL,
  `userId` int NOT NULL,
  `templateId` varchar(191) NOT NULL,
  `title` varchar(191) NOT NULL,
  `content` json NOT NULL,
  `createdAt` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updatedAt` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `Resume_userId_idx` (`userId`),
  KEY `idx_resume_user_updated` (`userId`,`updatedAt`),
  CONSTRAINT `Resume_userId_fkey` FOREIGN KEY (`userId`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 3. AI 会话（依赖 user、resume）
-- ============================================================
DROP TABLE IF EXISTS `ai_session`;
CREATE TABLE `ai_session` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` int NOT NULL,
  `type` enum('interview','chat') NOT NULL,
  `title` varchar(128) NOT NULL,
  `resume_id` varchar(10) DEFAULT NULL,
  `status` enum('active','archived','deleted') NOT NULL DEFAULT 'active',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user_type_updated` (`user_id`,`type`,`updated_at` DESC),
  KEY `idx_user_status` (`user_id`,`status`),
  KEY `idx_ai_session_resume` (`resume_id`),
  CONSTRAINT `ai_session_resume_id_fkey` FOREIGN KEY (`resume_id`) REFERENCES `resume` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `ai_session_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 4. AI 会话消息（依赖 ai_session）
-- ============================================================
DROP TABLE IF EXISTS `ai_session_message`;
CREATE TABLE `ai_session_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` bigint NOT NULL,
  `role` enum('system','user','assistant') NOT NULL,
  `kind` enum('normal') NOT NULL DEFAULT 'normal',
  `content` longtext NOT NULL,
  `prompt_tokens` int NOT NULL DEFAULT 0,
  `completion_tokens` int NOT NULL DEFAULT 0,
  `tool_calls` json DEFAULT NULL,
  `stream_status` enum('streaming','done','failed') NOT NULL DEFAULT 'done',
  `error_message` text DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_session_id` (`session_id`,`id`),
  CONSTRAINT `ai_session_message_session_id_fkey` FOREIGN KEY (`session_id`) REFERENCES `ai_session` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 5. 面试会话扩展（依赖 ai_session，主键即 session_id）
-- ============================================================
DROP TABLE IF EXISTS `interview_session`;
CREATE TABLE `interview_session` (
  `session_id` bigint NOT NULL,
  `resume_text` text NOT NULL,
  `job_title` varchar(128) DEFAULT NULL,
  `difficulty` enum('easy','medium','hard') NOT NULL DEFAULT 'medium',
  `category` varchar(64) DEFAULT NULL,
  `question_count` int NOT NULL DEFAULT 5,
  `job_description` varchar(256) DEFAULT NULL,
  `currentStep` enum('created','asking_question','waiting_answer','submitting_answer','evaluating','stopped','summarizing','finished') NOT NULL DEFAULT 'created',
  `currentRound` int NOT NULL DEFAULT 0,
  `started_at` datetime(3) DEFAULT NULL,
  `total_score` decimal(5,2) DEFAULT NULL,
  `summary` text DEFAULT NULL,
  `score_detail` json DEFAULT NULL,
  `plan` json DEFAULT NULL,
  `covered_dimensions` json DEFAULT NULL,
  `duration_sec` int DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL,
  PRIMARY KEY (`session_id`),
  CONSTRAINT `interview_session_session_id_fkey` FOREIGN KEY (`session_id`) REFERENCES `ai_session` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 6. 面试轮次（依赖 ai_session）
-- ============================================================
DROP TABLE IF EXISTS `interview_round`;
CREATE TABLE `interview_round` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` bigint NOT NULL,
  `round_index` int NOT NULL,
  `dimension` varchar(64) DEFAULT NULL,
  `question` text DEFAULT NULL,
  `answer` text DEFAULT NULL,
  `prompt_tokens` int DEFAULT NULL,
  `completion_tokens` int DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_round_session` (`session_id`,`round_index`),
  CONSTRAINT `interview_round_session_id_fkey` FOREIGN KEY (`session_id`) REFERENCES `ai_session` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7. 个人档案（依赖 user）
-- ============================================================
DROP TABLE IF EXISTS `personal_archive`;
CREATE TABLE `personal_archive` (
  `id` int NOT NULL AUTO_INCREMENT,
  `userId` int NOT NULL,
  `basic` json NOT NULL,
  `educations` json NOT NULL,
  `skills` text DEFAULT NULL,
  `version` int NOT NULL DEFAULT 0,
  `createdAt` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updatedAt` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `PersonalArchive_userId_key` (`userId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 8. 投递记录（依赖 user、resume）
-- ============================================================
DROP TABLE IF EXISTS `job_application`;
CREATE TABLE `job_application` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `userId` int NOT NULL,
  `resumeId` varchar(10) DEFAULT NULL,
  `resumeTitle` varchar(191) DEFAULT NULL,
  `company` varchar(191) NOT NULL,
  `jobTitle` varchar(191) NOT NULL,
  `jobDescription` text DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'applied',
  `appliedAt` datetime(3) NOT NULL,
  `statusChangedAt` datetime(3) NOT NULL,
  `note` text DEFAULT NULL,
  `createdAt` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updatedAt` datetime(3) DEFAULT NULL,
  `appliedDate` date GENERATED ALWAYS AS (CAST(`appliedAt` AS date)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `JobApplication_dedup_key` (`userId`,`company`,`jobTitle`,`appliedDate`),
  KEY `idx_ja_user_status` (`userId`,`status`),
  CONSTRAINT `JobApplication_resumeId_fkey` FOREIGN KEY (`resumeId`) REFERENCES `resume` (`id`) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT `JobApplication_userId_fkey` FOREIGN KEY (`userId`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 9. 投递状态变更事件（依赖 job_application、user）
-- ============================================================
DROP TABLE IF EXISTS `job_application_event`;
CREATE TABLE `job_application_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `applicationId` bigint NOT NULL,
  `userId` int NOT NULL,
  `fromStatus` varchar(20) DEFAULT NULL,
  `toStatus` varchar(20) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `occurredAt` datetime(3) NOT NULL,
  `createdAt` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `JobApplicationEvent_applicationId_idx` (`applicationId`),
  CONSTRAINT `JobApplicationEvent_applicationId_fkey` FOREIGN KEY (`applicationId`) REFERENCES `job_application` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `JobApplicationEvent_userId_fkey` FOREIGN KEY (`userId`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;