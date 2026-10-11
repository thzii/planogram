-- P0-006A post-run verification. Read-only.

SELECT 'TARGET_COUNTS' AS ReportSection, TABLE_NAME AS RecordType, TABLE_ROWS AS ApproximateCount
FROM information_schema.TABLES
WHERE TABLE_SCHEMA='retailvision_db' AND TABLE_TYPE='BASE TABLE'
ORDER BY TABLE_NAME;

SELECT 'EXACT_COUNTS' AS ReportSection, 'organization' AS RecordType, COUNT(*) AS RecordCount FROM retailvision_db.organization
UNION ALL SELECT 'EXACT_COUNTS', 'user', COUNT(*) FROM retailvision_db.`user`
UNION ALL SELECT 'EXACT_COUNTS', 'store', COUNT(*) FROM retailvision_db.store
UNION ALL SELECT 'EXACT_COUNTS', 'user_store', COUNT(*) FROM retailvision_db.user_store
UNION ALL SELECT 'EXACT_COUNTS', 'brand', COUNT(*) FROM retailvision_db.brand
UNION ALL SELECT 'EXACT_COUNTS', 'category', COUNT(*) FROM retailvision_db.category
UNION ALL SELECT 'EXACT_COUNTS', 'product', COUNT(*) FROM retailvision_db.product
UNION ALL SELECT 'EXACT_COUNTS', 'product_image', COUNT(*) FROM retailvision_db.product_image
UNION ALL SELECT 'EXACT_COUNTS', 'product_image_embedding', COUNT(*) FROM retailvision_db.product_image_embedding
UNION ALL SELECT 'EXACT_COUNTS', 'planogram', COUNT(*) FROM retailvision_db.planogram
UNION ALL SELECT 'EXACT_COUNTS', 'planogram_product', COUNT(*) FROM retailvision_db.planogram_product
UNION ALL SELECT 'EXACT_COUNTS', 'user_session', COUNT(*) FROM retailvision_db.user_session
UNION ALL SELECT 'EXACT_COUNTS', 'organization_registration', COUNT(*) FROM retailvision_db.organization_registration;

SELECT 'INTEGRITY_CHECK' AS ReportSection, CheckName, ViolationCount
FROM (
    SELECT 'store_missing_organization' CheckName, COUNT(*) ViolationCount
      FROM retailvision_db.store s LEFT JOIN retailvision_db.organization o ON o.OrgID=s.OrgID WHERE o.OrgID IS NULL
    UNION ALL SELECT 'user_missing_organization', COUNT(*)
      FROM retailvision_db.`user` u LEFT JOIN retailvision_db.organization o ON o.OrgID=u.OrgID
      WHERE u.OrgID IS NOT NULL AND o.OrgID IS NULL
    UNION ALL SELECT 'system_admin_has_organization', COUNT(*)
      FROM retailvision_db.`user` WHERE Role='SYSTEM_ADMIN' AND OrgID IS NOT NULL
    UNION ALL SELECT 'product_missing_parent', COUNT(*)
      FROM retailvision_db.product p LEFT JOIN retailvision_db.organization o ON o.OrgID=p.OrgID
      LEFT JOIN retailvision_db.brand b ON b.BrandID=p.BrandID
      LEFT JOIN retailvision_db.category c ON c.CategoryID=p.CategoryID
      WHERE o.OrgID IS NULL OR (p.BrandID IS NOT NULL AND b.BrandID IS NULL) OR (p.CategoryID IS NOT NULL AND c.CategoryID IS NULL)
    UNION ALL SELECT 'product_barcode_inferred_from_item_code', COUNT(*)
      FROM retailvision_db.product WHERE Barcode IS NOT NULL
    UNION ALL SELECT 'product_image_wrong_org_key', COUNT(*)
      FROM retailvision_db.product_image i JOIN retailvision_db.product p ON p.ProductID=i.ProductID
      WHERE i.ObjectKey NOT LIKE CONCAT('organizations/', p.OrgID, '/products/%')
    UNION ALL SELECT 'planogram_wrong_store_org_product', COUNT(*)
      FROM retailvision_db.planogram_product pp JOIN retailvision_db.planogram pg ON pg.PlanogramID=pp.PlanogramID
      JOIN retailvision_db.store s ON s.StoreID=pg.StoreID JOIN retailvision_db.product p ON p.ProductID=pp.ProductID
      WHERE BINARY s.OrgID<>BINARY p.OrgID
    UNION ALL SELECT 'orphan_foreign_key', COUNT(*)
      FROM information_schema.REFERENTIAL_CONSTRAINTS rc
      WHERE rc.CONSTRAINT_SCHEMA='retailvision_db' AND rc.UNIQUE_CONSTRAINT_SCHEMA IS NULL
) checks
ORDER BY CheckName;

SELECT 'CHECKSUM' AS ReportSection, 'organization' AS RecordType,
       SHA2(GROUP_CONCAT(CONCAT_WS('|', OrgID, OrgName, Status) ORDER BY OrgID SEPARATOR '\n'), 256) AS Digest
FROM retailvision_db.organization
UNION ALL SELECT 'CHECKSUM', 'user', SHA2(GROUP_CONCAT(CONCAT_WS('|', UserID, COALESCE(OrgID,''), Role, Username, IsActive) ORDER BY UserID SEPARATOR '\n'), 256) FROM retailvision_db.`user`
UNION ALL SELECT 'CHECKSUM', 'store', SHA2(GROUP_CONCAT(CONCAT_WS('|', StoreID, OrgID, COALESCE(StoreCode,''), StoreName, IsActive) ORDER BY StoreID SEPARATOR '\n'), 256) FROM retailvision_db.store
UNION ALL SELECT 'CHECKSUM', 'product', SHA2(GROUP_CONCAT(CONCAT_WS('|', ProductID, OrgID, SKU_Code, ProductName, COALESCE(ThumbnailObjectKey,''), IsActive) ORDER BY ProductID SEPARATOR '\n'), 256) FROM retailvision_db.product
UNION ALL SELECT 'CHECKSUM', 'product_image', SHA2(GROUP_CONCAT(CONCAT_WS('|', ProductImageID, ProductID, ObjectKey, Status) ORDER BY ProductImageID SEPARATOR '\n'), 256) FROM retailvision_db.product_image
UNION ALL SELECT 'CHECKSUM', 'planogram', SHA2(GROUP_CONCAT(CONCAT_WS('|', PlanogramID, StoreID, Code, Status) ORDER BY PlanogramID SEPARATOR '\n'), 256) FROM retailvision_db.planogram
UNION ALL SELECT 'CHECKSUM', 'planogram_product', SHA2(GROUP_CONCAT(CONCAT_WS('|', PlanogramProductID, PlanogramID, ProductID, ExpectedQuantity, COALESCE(ExpectedRow,''), COALESCE(ExpectedOrder,'')) ORDER BY PlanogramProductID SEPARATOR '\n'), 256) FROM retailvision_db.planogram_product;

SELECT 'FOREIGN_KEY_CHECK' AS ReportSection, @@foreign_key_checks AS Enabled;
