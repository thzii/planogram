-- Open with the RetailVision Local connection in DBeaver.
-- These queries only read demo data.
SELECT 'Organizations' AS Entity, COUNT(*) AS Total FROM organization
UNION ALL SELECT 'Users', COUNT(*) FROM user
UNION ALL SELECT 'Stores', COUNT(*) FROM store
UNION ALL SELECT 'Products', COUNT(*) FROM product
UNION ALL SELECT 'Planograms', COUNT(*) FROM planogram;

SELECT Username, Role, OrgID, FullName, IsActive
FROM user ORDER BY OrgID, Role, Username;

SELECT s.StoreCode, s.StoreName, o.OrgName, s.Region
FROM store s JOIN organization o ON o.OrgID = s.OrgID
ORDER BY o.OrgName, s.StoreCode;

SELECT p.SKU_Code, p.ProductName, b.BrandName, c.CategoryName, o.OrgName
FROM product p
JOIN organization o ON o.OrgID = p.OrgID
LEFT JOIN brand b ON b.BrandID = p.BrandID
LEFT JOIN category c ON c.CategoryID = p.CategoryID
ORDER BY o.OrgName, p.SKU_Code;

SELECT pg.Name AS Planogram, s.StoreName, p.ProductName,
       pp.ExpectedRow, pp.ExpectedOrder, pp.ExpectedQuantity
FROM planogram pg
JOIN store s ON s.StoreID = pg.StoreID
JOIN planogram_product pp ON pp.PlanogramID = pg.PlanogramID
JOIN product p ON p.ProductID = pp.ProductID
ORDER BY s.StoreCode, pg.Code, pp.ExpectedRow, pp.ExpectedOrder;
