-- P0-006A idempotent relational migration for disposable/reviewed environments.
-- Prerequisites:
--   1. retailvision_legacy is a restored COPY of the legacy source.
--   2. retailvision_db was created from the unchanged canonical schema.sql.
--   3. 002_legacy_preflight.sql has no non-zero BLOCKING_CHECK.
--   4. The media migration has rewritten only verified copies to managed URLs.
-- Never point this script at the original legacy database.

USE retailvision_db;

DELIMITER //
DROP PROCEDURE IF EXISTS retailvision_db.p0_006a_assert_safe//
CREATE PROCEDURE retailvision_db.p0_006a_assert_safe()
BEGIN
    DECLARE blocking_conflicts BIGINT DEFAULT 0;

    SELECT
        (SELECT COUNT(*) FROM (SELECT BrandName FROM retailvision_legacy.brand GROUP BY BrandName HAVING COUNT(*) > 1) x) +
        (SELECT COUNT(*) FROM (SELECT CategoryName FROM retailvision_legacy.category GROUP BY CategoryName HAVING COUNT(*) > 1) x) +
        (SELECT COUNT(*) FROM (SELECT OrgID, SKU_Code FROM retailvision_legacy.product GROUP BY OrgID, SKU_Code HAVING COUNT(*) > 1) x) +
        (SELECT COUNT(*) FROM retailvision_legacy.product p JOIN retailvision_legacy.brand b ON b.BrandID=p.BrandID WHERE BINARY p.OrgID<>BINARY b.OrgID) +
        (SELECT COUNT(*) FROM retailvision_legacy.product p JOIN retailvision_legacy.category c ON c.CategoryID=p.CategoryID WHERE BINARY p.OrgID<>BINARY c.OrgID) +
        (SELECT COUNT(*) FROM retailvision_legacy.planogram_product pp JOIN retailvision_legacy.planogram pg ON pg.PlanogramID=pp.PlanogramID JOIN retailvision_legacy.product p ON p.ProductID=pp.ProductID WHERE BINARY pg.OrgID<>BINARY p.OrgID) +
        (SELECT COUNT(*) FROM retailvision_legacy.`user` WHERE FullName IS NULL OR TRIM(FullName)='') +
        (SELECT COUNT(*) FROM retailvision_legacy.planogram WHERE ValidFrom IS NULL OR (ValidTo IS NOT NULL AND ValidTo<ValidFrom)) +
        (SELECT COUNT(*) FROM retailvision_legacy.planogram_product WHERE ExpectedQuantity IS NOT NULL AND ExpectedQuantity<0)
    INTO blocking_conflicts;

    IF blocking_conflicts <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'P0-006A blocked: source uniqueness or ownership conflict; inspect preflight report';
    END IF;

    IF EXISTS (
        SELECT 1 FROM retailvision_legacy.organization s JOIN retailvision_db.organization t ON t.OrgID=s.OrgID
        WHERE BINARY t.OrgName<>BINARY s.OrgName OR BINARY t.Status<>BINARY s.Status
           OR BINARY t.SubscriptionPlan<>BINARY s.SubscriptionPlan
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.brand s JOIN retailvision_db.brand t ON t.BrandID=s.BrandID
        WHERE BINARY t.BrandName<>BINARY s.BrandName OR t.IsActive<>s.IsActive
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.category s JOIN retailvision_db.category t ON t.CategoryID=s.CategoryID
        WHERE BINARY t.CategoryName<>BINARY s.CategoryName OR t.IsActive<>s.IsActive
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.product s JOIN retailvision_db.product t ON t.ProductID=s.ProductID
        WHERE BINARY t.OrgID<>BINARY s.OrgID OR BINARY t.SKU_Code<>BINARY s.SKU_Code OR BINARY t.ProductName<>BINARY s.ProductName
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.`user` s JOIN retailvision_db.`user` t ON t.UserID=s.UserID
        WHERE BINARY t.Username<>BINARY s.Username OR BINARY t.Role<>BINARY s.Role
           OR NOT (t.OrgID <=> CASE WHEN s.Role='SYSTEM_ADMIN' THEN NULL ELSE s.OrgID END)
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.planogram s JOIN retailvision_db.planogram t ON t.PlanogramID=s.PlanogramID
        WHERE BINARY t.StoreID<>BINARY s.StoreID OR BINARY t.Code<>BINARY s.Code
    ) OR EXISTS (
        SELECT 1 FROM (
            SELECT s.StoreID, MIN(os.OrgID) AS SourceOrgID, t.OrgID AS TargetOrgID,
                   s.StoreCode AS SourceStoreCode, t.StoreCode AS TargetStoreCode,
                   s.StoreName AS SourceStoreName, t.StoreName AS TargetStoreName,
                   COUNT(os.OrgID) AS OwnerCount
            FROM retailvision_legacy.store s
            JOIN retailvision_legacy.organization_store os ON os.StoreID=s.StoreID AND os.IsActive=1
            JOIN retailvision_db.store t ON t.StoreID=s.StoreID
            GROUP BY s.StoreID, t.OrgID, t.StoreCode, t.StoreName, s.StoreCode, s.StoreName
        ) store_conflicts
        WHERE OwnerCount=1 AND (BINARY TargetOrgID<>BINARY SourceOrgID
            OR NOT (TargetStoreCode <=> SourceStoreCode)
            OR BINARY TargetStoreName<>BINARY SourceStoreName)
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.product_reference_image s
        JOIN retailvision_legacy.product p ON p.ProductID=s.ProductID AND BINARY p.OrgID=BINARY s.OrgID
        JOIN retailvision_db.product_image t ON t.ProductImageID=s.ReferenceImageID
        WHERE s.ImageURL LIKE CONCAT('/api/media/files/', p.OrgID, '/products/%')
          AND (BINARY t.ProductID<>BINARY s.ProductID OR BINARY t.ImageURL<>BINARY s.ImageURL)
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.planogram_product s
        JOIN retailvision_db.planogram_product t ON t.PlanogramProductID=s.PlanogramProductID
        WHERE BINARY t.PlanogramID<>BINARY s.PlanogramID OR BINARY t.ProductID<>BINARY s.ProductID
           OR t.ExpectedQuantity<>COALESCE(s.ExpectedQuantity,1)
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.`user` s JOIN retailvision_db.`user` t
          ON t.Username=s.Username AND BINARY t.UserID<>BINARY s.UserID
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.brand s JOIN retailvision_db.brand t
          ON t.BrandName=s.BrandName AND BINARY t.BrandID<>BINARY s.BrandID
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.category s JOIN retailvision_db.category t
          ON t.CategoryName=s.CategoryName AND BINARY t.CategoryID<>BINARY s.CategoryID
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.product s JOIN retailvision_db.product t
          ON t.OrgID=s.OrgID AND t.SKU_Code=s.SKU_Code AND BINARY t.ProductID<>BINARY s.ProductID
    ) OR EXISTS (
        SELECT 1 FROM retailvision_legacy.planogram s JOIN retailvision_db.planogram t
          ON t.StoreID=s.StoreID AND t.Code=s.Code AND BINARY t.PlanogramID<>BINARY s.PlanogramID
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'P0-006A blocked: partial target contains a conflicting preserved ID';
    END IF;
END//
DELIMITER ;

CALL retailvision_db.p0_006a_assert_safe();
DROP PROCEDURE retailvision_db.p0_006a_assert_safe;

CREATE TEMPORARY TABLE p0_006a_metrics (
    SequenceNo INT NOT NULL,
    RecordType VARCHAR(64) NOT NULL,
    InsertedRows BIGINT NOT NULL
);

START TRANSACTION;

INSERT INTO retailvision_db.organization
    (OrgID, OrgName, ContactName, ContactEmail, ContactPhone, SubscriptionPlan, Status,
     CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.OrgID, s.OrgName, NULL, s.ContactEmail, s.ContactPhone, s.SubscriptionPlan, s.Status,
       s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.organization s
WHERE NOT EXISTS (SELECT 1 FROM retailvision_db.organization t WHERE t.OrgID=s.OrgID);
INSERT INTO p0_006a_metrics VALUES (10, 'organization', ROW_COUNT());

INSERT INTO retailvision_db.brand
    (BrandID, BrandName, Description, IsActive, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.BrandID, s.BrandName, NULL, s.IsActive, s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.brand s
WHERE NOT EXISTS (SELECT 1 FROM retailvision_db.brand t WHERE t.BrandID=s.BrandID);
INSERT INTO p0_006a_metrics VALUES (20, 'brand', ROW_COUNT());

INSERT INTO retailvision_db.category
    (CategoryID, CategoryName, Description, IsActive, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.CategoryID, s.CategoryName, NULL, s.IsActive, s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.category s
WHERE NOT EXISTS (SELECT 1 FROM retailvision_db.category t WHERE t.CategoryID=s.CategoryID);
INSERT INTO p0_006a_metrics VALUES (30, 'category', ROW_COUNT());

INSERT INTO retailvision_db.`user`
    (UserID, OrgID, Role, Username, PasswordHash, FullName, Email, Phone, LastLoginAt, IsActive,
     CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.UserID, CASE WHEN s.Role='SYSTEM_ADMIN' THEN NULL ELSE s.OrgID END,
       s.Role, s.Username, s.PasswordHash, s.FullName,
       s.Email, s.Phone, s.LastLoginAt, s.IsActive, s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.`user` s
WHERE s.FullName IS NOT NULL AND TRIM(s.FullName)<>''
  AND NOT EXISTS (SELECT 1 FROM retailvision_db.`user` t WHERE t.UserID=s.UserID);
INSERT INTO p0_006a_metrics VALUES (40, 'user', ROW_COUNT());

-- Exactly-one-owner rule deliberately quarantines store-004 and any ambiguous Store.
INSERT INTO retailvision_db.store
    (StoreID, OrgID, StoreCode, StoreName, Address, Region, GPS_Lat, GPS_Long,
     OwnerName, OwnerPhone, IsActive, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.StoreID, MIN(os.OrgID), s.StoreCode, s.StoreName, s.Address, s.Region,
       s.GPS_Lat, s.GPS_Long, s.OwnerName, s.OwnerPhone, s.IsActive,
       s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.store s
JOIN retailvision_legacy.organization_store os ON os.StoreID=s.StoreID AND os.IsActive=1
WHERE NOT EXISTS (SELECT 1 FROM retailvision_db.store t WHERE t.StoreID=s.StoreID)
GROUP BY s.StoreID, s.StoreCode, s.StoreName, s.Address, s.Region, s.GPS_Lat, s.GPS_Long,
         s.OwnerName, s.OwnerPhone, s.IsActive, s.CreatedAt, s.UpdatedAt
HAVING COUNT(os.OrgID)=1;
INSERT INTO p0_006a_metrics VALUES (50, 'store', ROW_COUNT());

INSERT INTO retailvision_db.product
    (ProductID, OrgID, SKU_Code, ProductName, BrandID, CategoryID, Barcode, Description,
     ThumbnailURL, ThumbnailObjectKey, IsActive, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.ProductID, s.OrgID, s.SKU_Code, s.ProductName, s.BrandID, s.CategoryID,
       NULL, NULL,
       CASE WHEN s.ReferenceImageUrl LIKE CONCAT('/api/media/files/', s.OrgID, '/products/%')
            THEN s.ReferenceImageUrl ELSE NULL END,
       CASE WHEN s.ReferenceImageUrl LIKE CONCAT('/api/media/files/', s.OrgID, '/products/%')
            THEN CONCAT('organizations/', s.OrgID, '/products/', SUBSTRING_INDEX(s.ReferenceImageUrl, '/', -1)) ELSE NULL END,
       s.IsActive, s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.product s
WHERE NOT EXISTS (SELECT 1 FROM retailvision_db.product t WHERE t.ProductID=s.ProductID);
INSERT INTO p0_006a_metrics VALUES (60, 'product', ROW_COUNT());

-- A managed URL exists only after the media tool copied and checksum-verified the object.
INSERT INTO retailvision_db.product_image
    (ProductImageID, ProductID, ImageURL, ObjectKey, OriginalFileName, MimeType,
     FileSizeBytes, Status, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT r.ReferenceImageID, r.ProductID, r.ImageURL,
       CONCAT('organizations/', p.OrgID, '/products/', SUBSTRING_INDEX(r.ImageURL, '/', -1)),
       NULL,
       CASE LOWER(SUBSTRING_INDEX(r.ImageURL, '.', -1))
         WHEN 'png' THEN 'image/png' WHEN 'jpg' THEN 'image/jpeg'
         WHEN 'gif' THEN 'image/gif' WHEN 'bmp' THEN 'image/bmp'
         WHEN 'wbmp' THEN 'image/vnd.wap.wbmp' ELSE NULL END,
       NULL, 'ACTIVE', COALESCE(r.CreatedAt, p.CreatedAt), NULL,
       COALESCE(r.UpdatedAt, r.CreatedAt, p.UpdatedAt, p.CreatedAt), NULL
FROM retailvision_legacy.product_reference_image r
JOIN retailvision_legacy.product p ON p.ProductID=r.ProductID AND BINARY p.OrgID=BINARY r.OrgID
JOIN retailvision_db.product cp ON cp.ProductID=r.ProductID AND BINARY cp.OrgID=BINARY p.OrgID
WHERE r.ImageURL LIKE CONCAT('/api/media/files/', p.OrgID, '/products/%')
  AND SUBSTRING_INDEX(r.ImageURL, '/', -1) REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|gif|bmp|wbmp)$'
  AND NOT EXISTS (SELECT 1 FROM retailvision_db.product_image t WHERE t.ProductImageID=r.ReferenceImageID);
INSERT INTO p0_006a_metrics VALUES (70, 'product_image', ROW_COUNT());

INSERT INTO retailvision_db.planogram
    (PlanogramID, StoreID, Code, Name, Description, ZoneCode, ZoneName, ValidFrom, ValidTo,
     Status, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.PlanogramID, s.StoreID, s.Code, s.Name, NULL, s.ZoneCode, s.ZoneName,
       s.ValidFrom, s.ValidTo, s.Status, s.CreatedAt, s.CreatedBy, s.UpdatedAt, NULL
FROM retailvision_legacy.planogram s
JOIN retailvision_db.store st ON st.StoreID=s.StoreID AND BINARY st.OrgID=BINARY s.OrgID
JOIN retailvision_db.`user` u ON u.UserID=s.CreatedBy
WHERE s.ValidFrom IS NOT NULL AND (s.ValidTo IS NULL OR s.ValidTo>=s.ValidFrom)
  AND NOT EXISTS (SELECT 1 FROM retailvision_db.planogram t WHERE t.PlanogramID=s.PlanogramID);
INSERT INTO p0_006a_metrics VALUES (80, 'planogram', ROW_COUNT());

INSERT INTO retailvision_db.planogram_product
    (PlanogramProductID, PlanogramID, ProductID, ExpectedQuantity, ExpectedRow,
     ExpectedOrder, ExpectedPosition, CreatedAt, CreatedBy, UpdatedAt, UpdatedBy)
SELECT s.PlanogramProductID, s.PlanogramID, s.ProductID, COALESCE(s.ExpectedQuantity, 1),
       s.ExpectedRow, s.ExpectedOrder, s.ExpectedPosition, s.CreatedAt, NULL, s.UpdatedAt, NULL
FROM retailvision_legacy.planogram_product s
JOIN retailvision_db.planogram pg ON pg.PlanogramID=s.PlanogramID
JOIN retailvision_db.store st ON st.StoreID=pg.StoreID
JOIN retailvision_db.product p ON p.ProductID=s.ProductID AND BINARY p.OrgID=BINARY st.OrgID
WHERE COALESCE(s.ExpectedQuantity, 1)>=0
  AND NOT EXISTS (SELECT 1 FROM retailvision_db.planogram_product t WHERE t.PlanogramProductID=s.PlanogramProductID);
INSERT INTO p0_006a_metrics VALUES (90, 'planogram_product', ROW_COUNT());

-- No inserts by design: user_store, user_session, embeddings, registrations.
COMMIT;

SELECT RecordType, InsertedRows FROM p0_006a_metrics ORDER BY SequenceNo;

SELECT 'QUARANTINED' AS Result, 'store' AS RecordType, COUNT(*) AS RecordCount
FROM retailvision_legacy.store s
LEFT JOIN retailvision_db.store t ON t.StoreID=s.StoreID
WHERE t.StoreID IS NULL
UNION ALL SELECT 'QUARANTINED', 'product_image', COUNT(*)
FROM retailvision_legacy.product_reference_image s
LEFT JOIN retailvision_db.product_image t ON t.ProductImageID=s.ReferenceImageID
WHERE t.ProductImageID IS NULL
UNION ALL SELECT 'UNMIGRATED_BY_POLICY', 'user_store', 0
UNION ALL SELECT 'UNMIGRATED_BY_POLICY', 'user_session', COUNT(*)
FROM retailvision_legacy.`user` WHERE RefreshToken IS NOT NULL OR RefreshTokenExpiry IS NOT NULL;

DROP TEMPORARY TABLE p0_006a_metrics;
