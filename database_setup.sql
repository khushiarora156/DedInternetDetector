-- =============================================================================
-- Dead Internet & Fake Engagement Detector - MySQL 8.0 Database Setup Script
-- =============================================================================
-- Creates the database and table mapped to SocialMediaAccount & AccountActivity.
-- Execute in MySQL 8.0:
--   mysql -u root -p < database_setup.sql
-- =============================================================================

CREATE DATABASE IF NOT EXISTS dead_internet_detector
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE dead_internet_detector;

CREATE TABLE IF NOT EXISTS social_media_accounts (
    account_id              VARCHAR(30) NOT NULL,
    username                VARCHAR(30) NOT NULL,
    followers               INT         NOT NULL DEFAULT 0,
    following               INT         NOT NULL DEFAULT 0,
    total_posts             INT         NOT NULL DEFAULT 0,
    account_age_days        INT         NOT NULL DEFAULT 0,
    average_likes           DOUBLE      NOT NULL DEFAULT 0.0,
    average_comments        DOUBLE      NOT NULL DEFAULT 0.0,
    repeated_comments       INT         NOT NULL DEFAULT 0,
    total_comments_observed INT         NOT NULL DEFAULT 0,
    comments_in_ten_minutes INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (account_id)
);
