-- Run once against the application database before deploying this version.
-- This permanently deletes user-configured AI provider and preference data.
DROP TABLE IF EXISTS `ai_provider`;
DROP TABLE IF EXISTS `ai_preference`;

-- These fields only stored the user's selected provider and model.
ALTER TABLE `ai_session`
    DROP COLUMN `provider_id`,
    DROP COLUMN `model_id`;
