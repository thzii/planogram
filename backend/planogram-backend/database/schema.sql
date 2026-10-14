-- ============================================================
-- RETAILVISION DATABASE SCHEMA
-- DBMS: MariaDB
-- Charset: utf8mb4
-- Storage Engine: InnoDB
--
-- This file is the canonical schema for a clean database.
-- Existing installations must use a reviewed data migration because the
-- ownership model for stores, brands, and categories changed.
-- ============================================================

CREATE DATABASE IF NOT EXISTS retailvision_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE retailvision_db;

CREATE TABLE organization (
    OrgID             VARCHAR(64)  NOT NULL,
    OrgName           VARCHAR(255) NOT NULL,
    ContactName       VARCHAR(150) NULL,
    ContactEmail      VARCHAR(255) NULL,
    ContactPhone      VARCHAR(30)  NULL,
    SubscriptionPlan  ENUM('TRIAL', 'PREMIUM') NOT NULL DEFAULT 'TRIAL',
    Status            ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
    CreatedAt         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy         VARCHAR(64) NULL,
    UpdatedAt         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy         VARCHAR(64) NULL,

    PRIMARY KEY (OrgID),
    INDEX idx_organization_status (Status),
    INDEX idx_organization_plan (SubscriptionPlan)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE store (
    StoreID       VARCHAR(64)  NOT NULL,
    OrgID         VARCHAR(64)  NOT NULL,
    StoreCode     VARCHAR(100) NULL,
    StoreName     VARCHAR(255) NOT NULL,
    Address       VARCHAR(500) NULL,
    Region        VARCHAR(150) NULL,
    GPS_Lat       DECIMAL(10, 7) NULL,
    GPS_Long      DECIMAL(10, 7) NULL,
    OwnerName     VARCHAR(150) NULL,
    OwnerPhone    VARCHAR(30) NULL,
    IsActive      BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy     VARCHAR(64) NULL,
    UpdatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy     VARCHAR(64) NULL,

    PRIMARY KEY (StoreID),
    UNIQUE KEY uq_store_org_code (OrgID, StoreCode),
    INDEX idx_store_org (OrgID),
    INDEX idx_store_active (IsActive),
    INDEX idx_store_region (Region),
    CONSTRAINT fk_store_organization
        FOREIGN KEY (OrgID) REFERENCES organization (OrgID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `user` (
    UserID        VARCHAR(64)  NOT NULL,
    OrgID         VARCHAR(64)  NULL,
    Role          ENUM('SYSTEM_ADMIN', 'ADMIN', 'SALES_MANAGER', 'FIELD_AGENT', 'TRIAL_USER') NOT NULL,
    Username      VARCHAR(100) NOT NULL,
    PasswordHash  VARCHAR(255) NOT NULL,
    FullName      VARCHAR(200) NOT NULL,
    Email         VARCHAR(255) NULL,
    Phone         VARCHAR(30)  NULL,
    LastLoginAt   DATETIME NULL,
    IsActive      BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy     VARCHAR(64) NULL,
    UpdatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy     VARCHAR(64) NULL,

    PRIMARY KEY (UserID),
    UNIQUE KEY uq_user_username (Username),
    INDEX idx_user_org (OrgID),
    INDEX idx_user_role (Role),
    INDEX idx_user_active (IsActive),
    INDEX idx_user_email (Email),
    CONSTRAINT fk_user_organization
        FOREIGN KEY (OrgID) REFERENCES organization (OrgID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_store (
    UserID      VARCHAR(64) NOT NULL,
    StoreID     VARCHAR(64) NOT NULL,
    AssignedAt  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    AssignedBy  VARCHAR(64) NULL,
    IsActive    BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UpdatedAt   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (UserID, StoreID),
    INDEX idx_user_store_store (StoreID),
    INDEX idx_user_store_active (IsActive),
    INDEX idx_user_store_assigned_by (AssignedBy),
    CONSTRAINT fk_user_store_user
        FOREIGN KEY (UserID) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_user_store_store
        FOREIGN KEY (StoreID) REFERENCES store (StoreID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_user_store_assigned_by
        FOREIGN KEY (AssignedBy) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE brand (
    BrandID      VARCHAR(64)  NOT NULL,
    BrandName    VARCHAR(255) NOT NULL,
    Description  TEXT NULL,
    IsActive     BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy    VARCHAR(64) NULL,
    UpdatedAt    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy    VARCHAR(64) NULL,

    PRIMARY KEY (BrandID),
    UNIQUE KEY uq_brand_name (BrandName),
    INDEX idx_brand_active (IsActive)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE category (
    CategoryID    VARCHAR(64)  NOT NULL,
    CategoryName  VARCHAR(255) NOT NULL,
    Description   TEXT NULL,
    IsActive      BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy     VARCHAR(64) NULL,
    UpdatedAt     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy     VARCHAR(64) NULL,

    PRIMARY KEY (CategoryID),
    UNIQUE KEY uq_category_name (CategoryName),
    INDEX idx_category_active (IsActive)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product (
    ProductID           VARCHAR(64)  NOT NULL,
    OrgID               VARCHAR(64)  NOT NULL,
    SKU_Code            VARCHAR(150) NOT NULL,
    ProductName         VARCHAR(255) NOT NULL,
    BrandID             VARCHAR(64)  NULL,
    CategoryID          VARCHAR(64)  NULL,
    Barcode             VARCHAR(100) NULL,
    Description         TEXT NULL,
    ThumbnailURL        VARCHAR(2048) NULL,
    ThumbnailObjectKey  VARCHAR(1024) NULL,
    IsActive            BOOLEAN NOT NULL DEFAULT TRUE,
    CreatedAt           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy           VARCHAR(64) NULL,
    UpdatedAt           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy           VARCHAR(64) NULL,

    PRIMARY KEY (ProductID),
    UNIQUE KEY uq_product_org_sku (OrgID, SKU_Code),
    INDEX idx_product_org (OrgID),
    INDEX idx_product_brand (BrandID),
    INDEX idx_product_category (CategoryID),
    INDEX idx_product_name (ProductName),
    INDEX idx_product_barcode (Barcode),
    INDEX idx_product_active (IsActive),
    CONSTRAINT fk_product_organization
        FOREIGN KEY (OrgID) REFERENCES organization (OrgID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_product_brand
        FOREIGN KEY (BrandID) REFERENCES brand (BrandID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_product_category
        FOREIGN KEY (CategoryID) REFERENCES category (CategoryID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_image (
    ProductImageID    VARCHAR(64)   NOT NULL,
    ProductID         VARCHAR(64)   NOT NULL,
    ImageURL          VARCHAR(2048) NOT NULL,
    ObjectKey         VARCHAR(1024) NOT NULL,
    OriginalFileName  VARCHAR(255) NULL,
    MimeType          VARCHAR(100) NULL,
    FileSizeBytes     BIGINT UNSIGNED NULL,
    Status            ENUM('ACTIVE', 'INACTIVE', 'PROCESSING', 'FAILED') NOT NULL DEFAULT 'ACTIVE',
    CreatedAt         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy         VARCHAR(64) NULL,
    UpdatedAt         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy         VARCHAR(64) NULL,

    PRIMARY KEY (ProductImageID),
    INDEX idx_product_image_product (ProductID),
    INDEX idx_product_image_status (Status),
    INDEX idx_product_image_created_by (CreatedBy),
    CONSTRAINT fk_product_image_product
        FOREIGN KEY (ProductID) REFERENCES product (ProductID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_image_embedding (
    EmbeddingID           VARCHAR(64)  NOT NULL,
    ProductImageID        VARCHAR(64)  NOT NULL,
    ModelName             VARCHAR(150) NOT NULL,
    ModelVersion          VARCHAR(100) NOT NULL,
    EmbeddingType         VARCHAR(100) NOT NULL DEFAULT 'IMAGE_FEATURE',
    VectorDimension       INT UNSIGNED NOT NULL,
    EmbeddingData         LONGTEXT NULL,
    VectorRef             VARCHAR(1024) NULL,
    PreprocessingVersion  VARCHAR(100) NOT NULL DEFAULT 'v1',
    Status                ENUM('READY', 'PROCESSING', 'FAILED', 'INACTIVE') NOT NULL DEFAULT 'PROCESSING',
    CreatedAt             DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy             VARCHAR(64) NULL,

    PRIMARY KEY (EmbeddingID),
    UNIQUE KEY uq_image_model_embedding (
        ProductImageID, ModelName, ModelVersion, EmbeddingType, PreprocessingVersion
    ),
    INDEX idx_embedding_image (ProductImageID),
    INDEX idx_embedding_model (ModelName, ModelVersion),
    INDEX idx_embedding_status (Status),
    CONSTRAINT fk_embedding_product_image
        FOREIGN KEY (ProductImageID) REFERENCES product_image (ProductImageID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE planogram (
    PlanogramID  VARCHAR(64)  NOT NULL,
    StoreID      VARCHAR(64)  NOT NULL,
    Code         VARCHAR(100) NOT NULL,
    Name         VARCHAR(255) NOT NULL,
    Description  TEXT NULL,
    ZoneCode     VARCHAR(100) NULL,
    ZoneName     VARCHAR(150) NULL,
    ValidFrom    DATE NOT NULL,
    ValidTo      DATE NULL,
    Status       ENUM('DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED') NOT NULL DEFAULT 'DRAFT',
    CreatedAt    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy    VARCHAR(64) NOT NULL,
    UpdatedAt    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy    VARCHAR(64) NULL,

    PRIMARY KEY (PlanogramID),
    UNIQUE KEY uq_planogram_store_code (StoreID, Code),
    INDEX idx_planogram_store (StoreID),
    INDEX idx_planogram_status (Status),
    INDEX idx_planogram_validity (ValidFrom, ValidTo),
    INDEX idx_planogram_created_by (CreatedBy),
    CONSTRAINT fk_planogram_store
        FOREIGN KEY (StoreID) REFERENCES store (StoreID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE planogram_product (
    PlanogramProductID  VARCHAR(64) NOT NULL,
    PlanogramID         VARCHAR(64) NOT NULL,
    ProductID           VARCHAR(64) NOT NULL,
    ExpectedQuantity    INT UNSIGNED NOT NULL DEFAULT 1,
    ExpectedRow         INT UNSIGNED NULL,
    ExpectedOrder       INT UNSIGNED NULL,
    ExpectedPosition    VARCHAR(150) NULL,
    CreatedAt           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CreatedBy           VARCHAR(64) NULL,
    UpdatedAt           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UpdatedBy           VARCHAR(64) NULL,

    PRIMARY KEY (PlanogramProductID),
    INDEX idx_planogram_product_planogram (PlanogramID),
    INDEX idx_planogram_product_product (ProductID),
    INDEX idx_planogram_product_lookup (PlanogramID, ProductID),
    CONSTRAINT fk_planogram_product_planogram
        FOREIGN KEY (PlanogramID) REFERENCES planogram (PlanogramID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_planogram_product_product
        FOREIGN KEY (ProductID) REFERENCES product (ProductID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_session (
    SessionID         VARCHAR(64)  NOT NULL,
    UserID            VARCHAR(64)  NOT NULL,
    RefreshTokenHash  VARCHAR(255) NOT NULL,
    ExpiresAt         DATETIME NOT NULL,
    RevokedAt         DATETIME NULL,
    DeviceInfo        VARCHAR(500) NULL,
    CreatedAt         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (SessionID),
    UNIQUE KEY uq_user_session_token (RefreshTokenHash),
    INDEX idx_user_session_user (UserID),
    INDEX idx_user_session_expiry (ExpiresAt),
    INDEX idx_user_session_revoked (RevokedAt),
    CONSTRAINT fk_user_session_user
        FOREIGN KEY (UserID) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE password_reset_token (
    ResetTokenID  VARCHAR(64) NOT NULL,
    UserID        VARCHAR(64) NOT NULL,
    TokenHash     CHAR(64) NOT NULL,
    ExpiresAt     DATETIME NOT NULL,
    UsedAt        DATETIME NULL,
    RequestedAt   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (ResetTokenID),
    UNIQUE KEY uq_password_reset_token_hash (TokenHash),
    INDEX idx_password_reset_token_user (UserID),
    INDEX idx_password_reset_token_expiry (ExpiresAt),
    CONSTRAINT fk_password_reset_token_user
        FOREIGN KEY (UserID) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE organization_registration (
    RegistrationID   VARCHAR(64)  NOT NULL,
    OrgName          VARCHAR(255) NOT NULL,
    ContactName      VARCHAR(150) NOT NULL,
    ContactEmail     VARCHAR(255) NOT NULL,
    ContactPhone     VARCHAR(30)  NULL,
    RequestedPlan    ENUM('TRIAL', 'PREMIUM') NOT NULL DEFAULT 'TRIAL',
    Status           ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    ReviewedBy       VARCHAR(64) NULL,
    ReviewedAt       DATETIME NULL,
    RejectionReason  TEXT NULL,
    CreatedAt        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UpdatedAt        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (RegistrationID),
    INDEX idx_registration_status (Status),
    INDEX idx_registration_email (ContactEmail),
    INDEX idx_registration_reviewed_by (ReviewedBy),
    CONSTRAINT fk_registration_reviewed_by
        FOREIGN KEY (ReviewedBy) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Audit foreign keys are added after the user table to resolve circular
-- organization/user dependencies during schema creation.
ALTER TABLE organization
    ADD CONSTRAINT fk_organization_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_organization_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE store
    ADD CONSTRAINT fk_store_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_store_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE `user`
    ADD CONSTRAINT fk_user_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_user_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE brand
    ADD CONSTRAINT fk_brand_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_brand_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE category
    ADD CONSTRAINT fk_category_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_category_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE product
    ADD CONSTRAINT fk_product_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_product_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE product_image
    ADD CONSTRAINT fk_product_image_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_product_image_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE product_image_embedding
    ADD CONSTRAINT fk_embedding_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE planogram
    ADD CONSTRAINT fk_planogram_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE RESTRICT,
    ADD CONSTRAINT fk_planogram_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

ALTER TABLE planogram_product
    ADD CONSTRAINT fk_planogram_product_created_by
        FOREIGN KEY (CreatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL,
    ADD CONSTRAINT fk_planogram_product_updated_by
        FOREIGN KEY (UpdatedBy) REFERENCES `user` (UserID) ON UPDATE CASCADE ON DELETE SET NULL;

SHOW TABLES;

SELECT TABLE_NAME, ENGINE, TABLE_COLLATION
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'retailvision_db'
  AND TABLE_TYPE = 'BASE TABLE'
ORDER BY TABLE_NAME;
