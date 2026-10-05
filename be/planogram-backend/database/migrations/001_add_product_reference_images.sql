CREATE TABLE IF NOT EXISTS `PRODUCT_REFERENCE_IMAGE` (
    `ReferenceImageID` VARCHAR(36) NOT NULL,
    `ProductID` VARCHAR(36) NOT NULL,
    `OrgID` VARCHAR(36) NOT NULL,
    `ImageURL` VARCHAR(700) NOT NULL,
    `CreatedAt` DATETIME(6) NOT NULL,
    `UpdatedAt` DATETIME(6) NULL,
    PRIMARY KEY (`ReferenceImageID`),
    CONSTRAINT `UQ_ProductReferenceImage_Product_URL`
        UNIQUE (`ProductID`, `ImageURL`),
    CONSTRAINT `FK_ProductReferenceImage_Product`
        FOREIGN KEY (`ProductID`) REFERENCES `PRODUCT` (`ProductID`)
        ON DELETE CASCADE
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE INDEX IF NOT EXISTS `IX_ProductReferenceImage_Org_Product`
    ON `PRODUCT_REFERENCE_IMAGE` (`OrgID`, `ProductID`);

INSERT INTO `PRODUCT_REFERENCE_IMAGE` (
    `ReferenceImageID`,
    `ProductID`,
    `OrgID`,
    `ImageURL`,
    `CreatedAt`,
    `UpdatedAt`
)
SELECT
    UUID(),
    `ProductID`,
    `OrgID`,
    TRIM(`ReferenceImageUrl`),
    COALESCE(`CreatedAt`, CURRENT_TIMESTAMP(6)),
    `UpdatedAt`
FROM `PRODUCT`
WHERE `ReferenceImageUrl` IS NOT NULL
  AND TRIM(`ReferenceImageUrl`) <> ''
ON DUPLICATE KEY UPDATE
    `ImageURL` = VALUES(`ImageURL`);
