-- Manual, review-only migration for the inspected MariaDB 12.3.2 retailvision_db schema.
-- No Flyway/Liquibase runner is configured. Do not execute as part of application startup.
-- Re-run safe for this table definition: IF NOT EXISTS + an anti-join backfill preserve IDs.
-- If a table with this name already exists, compare its definition before running this file.
-- Full 1000-character uniqueness uses MariaDB's long UNIQUE/HASH support (10.5+).
-- ImageURL alone uses a binary collation so case/accent-distinct URLs remain distinct.
CREATE TABLE IF NOT EXISTS `product_reference_image` (
    `ReferenceImageID` VARCHAR(36) NOT NULL,
    `ProductID` VARCHAR(36) NOT NULL,
    `OrgID` VARCHAR(36) NOT NULL,
    `ImageURL` VARCHAR(1000) COLLATE utf8mb4_bin NOT NULL,
    `CreatedAt` TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `UpdatedAt` TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`ReferenceImageID`),
    CONSTRAINT `UQ_ProductReferenceImage_Product_URL` UNIQUE (`ProductID`, `ImageURL`),
    INDEX `IX_ProductReferenceImage_Product` (`ProductID`),
    INDEX `IX_ProductReferenceImage_Org_Product` (`OrgID`, `ProductID`),
    CONSTRAINT `FK_ProductReferenceImage_Product`
        FOREIGN KEY (`ProductID`) REFERENCES `product` (`ProductID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Retain all products and their legacy URL column. Do not regenerate existing reference IDs.
INSERT INTO `product_reference_image` (
    `ReferenceImageID`, `ProductID`, `OrgID`, `ImageURL`, `CreatedAt`, `UpdatedAt`
)
SELECT UUID(), p.`ProductID`, p.`OrgID`, TRIM(p.`ReferenceImageUrl`),
       p.`CreatedAt`, p.`UpdatedAt`
FROM `product` p
WHERE p.`ReferenceImageUrl` IS NOT NULL
  AND TRIM(p.`ReferenceImageUrl`) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM `product_reference_image` r
      WHERE r.`ProductID` = p.`ProductID`
        AND r.`ImageURL` = TRIM(p.`ReferenceImageUrl`) COLLATE utf8mb4_bin
  );
