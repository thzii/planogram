-- P0-006A read-only preflight.
-- Expected layout: retailvision_legacy = restored source copy,
-- retailvision_db = clean canonical target created from database/schema.sql.
-- This script never mutates either schema.

SELECT 'SOURCE_COUNTS' AS ReportSection, 'organization' AS RecordType, COUNT(*) AS RecordCount FROM retailvision_legacy.organization
UNION ALL SELECT 'SOURCE_COUNTS', 'user', COUNT(*) FROM retailvision_legacy.`user`
UNION ALL SELECT 'SOURCE_COUNTS', 'store', COUNT(*) FROM retailvision_legacy.store
UNION ALL SELECT 'SOURCE_COUNTS', 'brand', COUNT(*) FROM retailvision_legacy.brand
UNION ALL SELECT 'SOURCE_COUNTS', 'category', COUNT(*) FROM retailvision_legacy.category
UNION ALL SELECT 'SOURCE_COUNTS', 'product', COUNT(*) FROM retailvision_legacy.product
UNION ALL SELECT 'SOURCE_COUNTS', 'product_reference_image', COUNT(*) FROM retailvision_legacy.product_reference_image
UNION ALL SELECT 'SOURCE_COUNTS', 'planogram', COUNT(*) FROM retailvision_legacy.planogram
UNION ALL SELECT 'SOURCE_COUNTS', 'planogram_product', COUNT(*) FROM retailvision_legacy.planogram_product;

-- Rows returned here are migration exceptions, never implicit defaults.
SELECT 'UNRESOLVED_STORE_OWNER' AS ExceptionType, s.StoreID AS RecordID,
       CONCAT('activeOwners=', COUNT(os.OrgID)) AS Reason,
       'Store cannot enter canonical store until exactly one owner is approved' AS Impact
FROM retailvision_legacy.store s
LEFT JOIN retailvision_legacy.organization_store os
  ON os.StoreID = s.StoreID AND os.IsActive = 1
GROUP BY s.StoreID
HAVING COUNT(os.OrgID) <> 1;

SELECT 'USER_STORE_NO_SOURCE' AS ExceptionType, NULL AS RecordID,
       'Legacy schema has no evidence-backed staff/store assignment table' AS Reason,
       'Canonical user_store remains empty; FIELD_AGENT store access is restricted' AS Impact;

SELECT 'RAW_REFRESH_TOKEN_REVOKED' AS ExceptionType, UserID AS RecordID,
       'Raw legacy refresh token is intentionally not migrated' AS Reason,
       'User must sign in again' AS Impact
FROM retailvision_legacy.`user`
WHERE RefreshToken IS NOT NULL OR RefreshTokenExpiry IS NOT NULL;

SELECT 'USER_REQUIRED_FIELD_MISSING' AS ExceptionType, UserID AS RecordID,
       'Legacy FullName is null or blank' AS Reason,
       'User is quarantined because canonical FullName is required' AS Impact
FROM retailvision_legacy.`user`
WHERE FullName IS NULL OR TRIM(FullName)='';

SELECT 'ITEM_CODE_NOT_MAPPED' AS ExceptionType, ProductID AS RecordID,
       CONCAT('nonNull=', Item_Code IS NOT NULL,
              '; equalsSku=', BINARY COALESCE(Item_Code, '') = BINARY SKU_Code) AS Reason,
       'Canonical Barcode remains NULL; SKU_Code comes only from legacy SKU_Code' AS Impact
FROM retailvision_legacy.product
WHERE Item_Code IS NOT NULL;

SELECT 'ITEM_CODE_PROFILE' AS ReportSection,
       COUNT(*) AS Products,
       SUM(Item_Code IS NULL OR Item_Code = '') AS NullOrBlank,
       SUM(BINARY Item_Code = BINARY SKU_Code) AS EqualToSku,
       COUNT(DISTINCT NULLIF(Item_Code, '')) AS DistinctNonBlank,
       SUM(Item_Code REGEXP '^[0-9]{8,14}$') AS BarcodeShaped
FROM retailvision_legacy.product;

SELECT 'ITEM_CODE_DUPLICATE' AS ExceptionType, Item_Code AS RecordID,
       CONCAT('count=', COUNT(*)) AS Reason,
       'Cannot be treated as a globally unique barcode' AS Impact
FROM retailvision_legacy.product
WHERE Item_Code IS NOT NULL AND Item_Code <> ''
GROUP BY Item_Code
HAVING COUNT(*) > 1;

SELECT 'UNVERIFIED_PRODUCT_MEDIA' AS ExceptionType, r.ReferenceImageID AS RecordID,
       CASE
         WHEN p.ProductID IS NULL THEN 'Missing Product'
         WHEN BINARY r.OrgID <> BINARY p.OrgID THEN 'Reference/Product organization mismatch'
         WHEN r.ImageURL NOT LIKE '/api/media/files/%' THEN 'Media copy has not produced a managed URL'
         ELSE 'Managed URL does not match Product organization/folder convention'
       END AS Reason,
       'Reference image is quarantined and not inserted into product_image' AS Impact
FROM retailvision_legacy.product_reference_image r
LEFT JOIN retailvision_legacy.product p ON p.ProductID = r.ProductID
WHERE p.ProductID IS NULL
   OR BINARY r.OrgID <> BINARY p.OrgID
   OR r.ImageURL NOT LIKE CONCAT('/api/media/files/', p.OrgID, '/products/%');

-- Blocking data conflicts: a migration run must not start while any count is non-zero.
SELECT 'BLOCKING_CHECK' AS ReportSection, CheckName, ConflictCount
FROM (
    SELECT 'duplicate_global_brand_name' CheckName, COUNT(*) ConflictCount FROM (
        SELECT BrandName FROM retailvision_legacy.brand GROUP BY BrandName HAVING COUNT(*) > 1
    ) x
    UNION ALL SELECT 'duplicate_global_category_name', COUNT(*) FROM (
        SELECT CategoryName FROM retailvision_legacy.category GROUP BY CategoryName HAVING COUNT(*) > 1
    ) x
    UNION ALL SELECT 'duplicate_org_sku', COUNT(*) FROM (
        SELECT OrgID, SKU_Code FROM retailvision_legacy.product GROUP BY OrgID, SKU_Code HAVING COUNT(*) > 1
    ) x
    UNION ALL SELECT 'duplicate_store_code_per_owner', COUNT(*) FROM (
        SELECT os.OrgID, s.StoreCode
        FROM retailvision_legacy.store s
        JOIN retailvision_legacy.organization_store os ON os.StoreID=s.StoreID AND os.IsActive=1
        GROUP BY os.OrgID, s.StoreCode HAVING COUNT(*) > 1
    ) x
    UNION ALL SELECT 'duplicate_planogram_code_per_store', COUNT(*) FROM (
        SELECT StoreID, Code FROM retailvision_legacy.planogram GROUP BY StoreID, Code HAVING COUNT(*) > 1
    ) x
    UNION ALL SELECT 'product_wrong_brand_owner', COUNT(*)
      FROM retailvision_legacy.product p JOIN retailvision_legacy.brand b ON b.BrandID=p.BrandID
      WHERE BINARY p.OrgID <> BINARY b.OrgID
    UNION ALL SELECT 'product_wrong_category_owner', COUNT(*)
      FROM retailvision_legacy.product p JOIN retailvision_legacy.category c ON c.CategoryID=p.CategoryID
      WHERE BINARY p.OrgID <> BINARY c.OrgID
    UNION ALL SELECT 'planogram_wrong_store_owner', COUNT(*)
      FROM retailvision_legacy.planogram p
      LEFT JOIN retailvision_legacy.organization_store os
        ON os.StoreID=p.StoreID AND os.IsActive=1 AND BINARY os.OrgID=BINARY p.OrgID
      WHERE os.StoreID IS NULL
    UNION ALL SELECT 'planogram_product_cross_org', COUNT(*)
      FROM retailvision_legacy.planogram_product pp
      JOIN retailvision_legacy.planogram pg ON pg.PlanogramID=pp.PlanogramID
      JOIN retailvision_legacy.product p ON p.ProductID=pp.ProductID
      WHERE BINARY pg.OrgID <> BINARY p.OrgID
    UNION ALL SELECT 'planogram_invalid_date', COUNT(*)
      FROM retailvision_legacy.planogram WHERE ValidFrom IS NULL OR (ValidTo IS NOT NULL AND ValidTo < ValidFrom)
    UNION ALL SELECT 'planogram_product_invalid_quantity', COUNT(*)
      FROM retailvision_legacy.planogram_product WHERE ExpectedQuantity IS NOT NULL AND ExpectedQuantity < 0
) checks
ORDER BY CheckName;
