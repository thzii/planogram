USE retailvision_dev;

-- Idempotent relational demo seed for the current local database.
-- It intentionally does not create fake product_image / embedding rows because
-- those rows must reference real MinIO objects produced by the application.
START TRANSACTION;

-- ---------------------------------------------------------------------------
-- Global catalog
-- ---------------------------------------------------------------------------
INSERT INTO brand (BrandID, BrandName, Description, IsActive) VALUES
('brand-seed-aquafina', 'Aquafina', 'Bottled water', TRUE),
('brand-seed-highlands', 'Highlands Coffee', 'Vietnamese coffee products', TRUE),
('brand-seed-lipton', 'Lipton', 'Tea and ready-to-drink products', TRUE),
('brand-seed-milo', 'Milo', 'Malted chocolate beverages', TRUE),
('brand-seed-omo', 'OMO', 'Laundry care products', TRUE),
('brand-seed-acecook', 'Acecook', 'Instant food products', TRUE),
('brand-seed-orion', 'Orion', 'Biscuits and snacks', TRUE),
('brand-seed-vinamilk', 'Vinamilk', 'Dairy products', TRUE)
ON DUPLICATE KEY UPDATE Description = VALUES(Description), IsActive = VALUES(IsActive);

INSERT INTO category (CategoryID, CategoryName, Description, IsActive) VALUES
('category-test-beverages', 'Beverages', 'Soft drinks, tea, coffee and water', TRUE),
('category-seed-dairy', 'Dairy', 'Milk and dairy beverages', TRUE),
('category-seed-instant-food', 'Instant Food', 'Noodles and convenient meals', TRUE),
('category-seed-snacks', 'Snacks', 'Biscuits, chips and confectionery', TRUE),
('category-seed-home-care', 'Home Care', 'Household and laundry care', TRUE)
ON DUPLICATE KEY UPDATE Description = VALUES(Description), IsActive = VALUES(IsActive);

-- ---------------------------------------------------------------------------
-- Products: exactly four seeded products allocated to each current store.
-- Products remain organization-owned; allocation to a store is represented by
-- its planogram_product rows.
-- ---------------------------------------------------------------------------
INSERT INTO product
(ProductID, OrgID, SKU_Code, ProductName, BrandID, CategoryID, Barcode, Description, IsActive, CreatedBy, UpdatedBy)
VALUES
-- RetailVision Local Demo Store (two existing products plus two new products)
('product-seed-local-water', 'org-local-dev', 'LOCAL-WATER-500', 'Aquafina Water 500ml', 'brand-seed-aquafina', 'category-test-beverages', '8934588012228', 'Local demo bottled water', TRUE, 'user-local-admin', 'user-local-admin'),
('product-seed-local-tea', 'org-local-dev', 'LOCAL-TEA-450', 'Lipton Lemon Tea 450ml', 'brand-seed-lipton', 'category-test-beverages', '8934868154129', 'Local demo lemon tea', TRUE, 'user-local-admin', 'user-local-admin'),

-- Alpha Ha Noi store
('product-seed-alpha-hn-coke', 'org-test-alpha', 'AHN-COKE-330', 'Coca-Cola Original 330ml', 'brand-test-cocacola', 'category-test-beverages', '8935049501018', 'Carbonated soft drink', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hn-pepsi', 'org-test-alpha', 'AHN-PEPSI-330', 'Pepsi Cola 330ml', 'brand-test-pepsi', 'category-test-beverages', '8934588232015', 'Carbonated cola drink', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hn-water', 'org-test-alpha', 'AHN-WATER-500', 'Aquafina Water 500ml', 'brand-seed-aquafina', 'category-test-beverages', '8934588012204', 'Purified bottled water', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hn-tea', 'org-test-alpha', 'AHN-TEA-450', 'Lipton Lemon Tea 450ml', 'brand-seed-lipton', 'category-test-beverages', '8934868154105', 'Ready-to-drink lemon tea', TRUE, 'user-alpha-admin', 'user-alpha-admin'),

-- Alpha Ho Chi Minh store
('product-seed-alpha-hcm-coffee', 'org-test-alpha', 'AHCM-COFFEE-235', 'Highlands Black Coffee 235ml', 'brand-seed-highlands', 'category-test-beverages', '8936065381014', 'Ready-to-drink black coffee', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hcm-milo', 'org-test-alpha', 'AHCM-MILO-180', 'Milo Chocolate Drink 180ml', 'brand-seed-milo', 'category-seed-dairy', '8934804026312', 'Malted chocolate milk drink', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hcm-milk', 'org-test-alpha', 'AHCM-MILK-180', 'Vinamilk Fresh Milk 180ml', 'brand-seed-vinamilk', 'category-seed-dairy', '8934673570015', 'UHT fresh milk', TRUE, 'user-alpha-admin', 'user-alpha-admin'),
('product-seed-alpha-hcm-omo', 'org-test-alpha', 'AHCM-OMO-800', 'OMO Laundry Detergent 800g', 'brand-seed-omo', 'category-seed-home-care', '8934868162018', 'Powder laundry detergent', TRUE, 'user-alpha-admin', 'user-alpha-admin'),

-- Beta Da Nang store
('product-seed-beta-dn-noodle1', 'org-test-beta', 'BDN-NOODLE-HAOHAO', 'Hao Hao Shrimp Noodles 75g', 'brand-seed-acecook', 'category-seed-instant-food', '8934563138167', 'Spicy and sour instant noodles', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-dn-noodle2', 'org-test-beta', 'BDN-NOODLE-PHODE', 'Pho De Nhat Beef 65g', 'brand-seed-acecook', 'category-seed-instant-food', '8934563520139', 'Instant beef pho', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-dn-chocopie', 'org-test-beta', 'BDN-CHOCO-12', 'Orion ChocoPie 12 Pack', 'brand-seed-orion', 'category-seed-snacks', '8936036020522', 'Chocolate coated marshmallow cakes', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-dn-milk', 'org-test-beta', 'BDN-MILK-180', 'Vinamilk Fresh Milk 180ml', 'brand-seed-vinamilk', 'category-seed-dairy', '8934673570114', 'UHT fresh milk', TRUE, 'user-beta-admin', 'user-beta-admin'),

-- Beta Can Tho store
('product-seed-beta-ct-coke', 'org-test-beta', 'BCT-COKE-330', 'Coca-Cola Zero 330ml', 'brand-test-cocacola', 'category-test-beverages', '8935049501216', 'Zero sugar cola', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-ct-pepsi', 'org-test-beta', 'BCT-PEPSI-330', 'Pepsi Zero 330ml', 'brand-test-pepsi', 'category-test-beverages', '8934588232213', 'Zero sugar cola', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-ct-water', 'org-test-beta', 'BCT-WATER-500', 'Aquafina Water 500ml', 'brand-seed-aquafina', 'category-test-beverages', '8934588012402', 'Purified bottled water', TRUE, 'user-beta-admin', 'user-beta-admin'),
('product-seed-beta-ct-chocopie', 'org-test-beta', 'BCT-CHOCO-6', 'Orion ChocoPie 6 Pack', 'brand-seed-orion', 'category-seed-snacks', '8936036020621', 'Chocolate coated marshmallow cakes', TRUE, 'user-beta-admin', 'user-beta-admin')
ON DUPLICATE KEY UPDATE
ProductName = VALUES(ProductName), BrandID = VALUES(BrandID), CategoryID = VALUES(CategoryID),
Barcode = VALUES(Barcode), Description = VALUES(Description), IsActive = TRUE, UpdatedBy = VALUES(UpdatedBy);

-- Make the two pre-existing local products consistent with the global catalog.
UPDATE product SET CategoryID = 'category-test-beverages', IsActive = TRUE, UpdatedBy = 'user-local-admin'
WHERE ProductID IN ('product-test-coke', 'product-test-pepsi') AND OrgID = 'org-local-dev';

-- ---------------------------------------------------------------------------
-- One active four-product planogram per store
-- ---------------------------------------------------------------------------
INSERT INTO planogram
(PlanogramID, StoreID, Code, Name, Description, ZoneCode, ZoneName, ValidFrom, ValidTo, Status, CreatedBy, UpdatedBy)
VALUES
('planogram-seed-local', 'store-local-demo', 'SEED-LOCAL-01', 'Local Beverage Shelf', 'Four-product local demonstration shelf', 'BEV-01', 'Beverage Zone', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 'ACTIVE', 'user-local-admin', 'user-local-admin'),
('planogram-seed-alpha-hn', 'store-alpha-hanoi', 'SEED-AHN-01', 'Alpha Ha Noi Beverage Shelf', 'Cold beverage assortment', 'COOLER-01', 'Front Cooler', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 'ACTIVE', 'user-alpha-admin', 'user-alpha-admin'),
('planogram-seed-alpha-hcm', 'store-alpha-hcm', 'SEED-AHCM-01', 'Alpha HCM Mixed Shelf', 'Coffee, dairy and home care assortment', 'AISLE-03', 'Daily Essentials', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 'ACTIVE', 'user-alpha-admin', 'user-alpha-admin'),
('planogram-seed-beta-dn', 'store-beta-danang', 'SEED-BDN-01', 'Beta Da Nang Convenience Shelf', 'Instant food and snack assortment', 'AISLE-02', 'Convenience Food', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 'ACTIVE', 'user-beta-admin', 'user-beta-admin'),
('planogram-seed-beta-ct', 'store-beta-cantho', 'SEED-BCT-01', 'Beta Can Tho Beverage Shelf', 'Beverage and snack assortment', 'COOLER-02', 'Checkout Cooler', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 'ACTIVE', 'user-beta-admin', 'user-beta-admin')
ON DUPLICATE KEY UPDATE Name = VALUES(Name), Description = VALUES(Description), ZoneCode = VALUES(ZoneCode),
ZoneName = VALUES(ZoneName), ValidFrom = VALUES(ValidFrom), ValidTo = VALUES(ValidTo), Status = VALUES(Status), UpdatedBy = VALUES(UpdatedBy);

INSERT INTO planogram_product
(PlanogramProductID, PlanogramID, ProductID, ExpectedQuantity, ExpectedRow, ExpectedOrder, ExpectedPosition, CreatedBy, UpdatedBy)
VALUES
('pp-seed-local-1', 'planogram-seed-local', 'product-test-coke', 4, 1, 1, 'Top shelf - left', 'user-local-admin', 'user-local-admin'),
('pp-seed-local-2', 'planogram-seed-local', 'product-test-pepsi', 4, 1, 2, 'Top shelf - right', 'user-local-admin', 'user-local-admin'),
('pp-seed-local-3', 'planogram-seed-local', 'product-seed-local-water', 6, 2, 1, 'Bottom shelf - left', 'user-local-admin', 'user-local-admin'),
('pp-seed-local-4', 'planogram-seed-local', 'product-seed-local-tea', 6, 2, 2, 'Bottom shelf - right', 'user-local-admin', 'user-local-admin'),
('pp-seed-ahn-1', 'planogram-seed-alpha-hn', 'product-seed-alpha-hn-coke', 6, 1, 1, 'Row 1 - position 1', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahn-2', 'planogram-seed-alpha-hn', 'product-seed-alpha-hn-pepsi', 6, 1, 2, 'Row 1 - position 2', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahn-3', 'planogram-seed-alpha-hn', 'product-seed-alpha-hn-water', 8, 2, 1, 'Row 2 - position 1', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahn-4', 'planogram-seed-alpha-hn', 'product-seed-alpha-hn-tea', 8, 2, 2, 'Row 2 - position 2', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahcm-1', 'planogram-seed-alpha-hcm', 'product-seed-alpha-hcm-coffee', 5, 1, 1, 'Eye level - left', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahcm-2', 'planogram-seed-alpha-hcm', 'product-seed-alpha-hcm-milo', 5, 1, 2, 'Eye level - right', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahcm-3', 'planogram-seed-alpha-hcm', 'product-seed-alpha-hcm-milk', 6, 2, 1, 'Lower shelf - left', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-ahcm-4', 'planogram-seed-alpha-hcm', 'product-seed-alpha-hcm-omo', 3, 2, 2, 'Lower shelf - right', 'user-alpha-admin', 'user-alpha-admin'),
('pp-seed-bdn-1', 'planogram-seed-beta-dn', 'product-seed-beta-dn-noodle1', 10, 1, 1, 'Top row - left', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bdn-2', 'planogram-seed-beta-dn', 'product-seed-beta-dn-noodle2', 10, 1, 2, 'Top row - right', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bdn-3', 'planogram-seed-beta-dn', 'product-seed-beta-dn-chocopie', 4, 2, 1, 'Bottom row - left', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bdn-4', 'planogram-seed-beta-dn', 'product-seed-beta-dn-milk', 6, 2, 2, 'Bottom row - right', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bct-1', 'planogram-seed-beta-ct', 'product-seed-beta-ct-coke', 6, 1, 1, 'Cooler row 1 - left', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bct-2', 'planogram-seed-beta-ct', 'product-seed-beta-ct-pepsi', 6, 1, 2, 'Cooler row 1 - right', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bct-3', 'planogram-seed-beta-ct', 'product-seed-beta-ct-water', 8, 2, 1, 'Cooler row 2 - left', 'user-beta-admin', 'user-beta-admin'),
('pp-seed-bct-4', 'planogram-seed-beta-ct', 'product-seed-beta-ct-chocopie', 4, 2, 2, 'Checkout shelf', 'user-beta-admin', 'user-beta-admin')
ON DUPLICATE KEY UPDATE ExpectedQuantity = VALUES(ExpectedQuantity), ExpectedRow = VALUES(ExpectedRow),
ExpectedOrder = VALUES(ExpectedOrder), ExpectedPosition = VALUES(ExpectedPosition), UpdatedBy = VALUES(UpdatedBy);

-- ---------------------------------------------------------------------------
-- Store access assignments for role-based tests
-- ---------------------------------------------------------------------------
INSERT INTO user_store (UserID, StoreID, AssignedBy, IsActive)
VALUES
('user-alpha-manager', 'store-alpha-hanoi', 'user-alpha-admin', TRUE),
('user-alpha-manager', 'store-alpha-hcm', 'user-alpha-admin', TRUE),
('user-alpha-agent', 'store-alpha-hanoi', 'user-alpha-admin', TRUE),
('user-beta-manager', 'store-beta-danang', 'user-beta-admin', TRUE),
('user-beta-manager', 'store-beta-cantho', 'user-beta-admin', TRUE),
('user-beta-agent', 'store-beta-danang', 'user-beta-admin', TRUE)
ON DUPLICATE KEY UPDATE AssignedBy = VALUES(AssignedBy), IsActive = TRUE, AssignedAt = CURRENT_TIMESTAMP;

-- Registration queue samples for SYSTEM_ADMIN UI.
INSERT INTO organization_registration
(RegistrationID, OrgName, ContactName, ContactEmail, ContactPhone, RequestedPlan, Status, ReviewedBy, ReviewedAt, RejectionReason)
VALUES
('registration-seed-pending-premium', 'Sunrise Retail Group', 'Nguyen Minh Anh', 'onboarding.sunrise@example.test', '0908000101', 'PREMIUM', 'PENDING', NULL, NULL, NULL),
('registration-seed-pending-trial', 'Green Basket Mart', 'Tran Gia Han', 'hello.greenbasket@example.test', '0908000102', 'TRIAL', 'PENDING', NULL, NULL, NULL),
('registration-seed-rejected', 'Duplicate Demo Retail', 'Le Thanh Nam', 'duplicate.demo@example.test', '0908000103', 'TRIAL', 'REJECTED', '367f8568-a1f0-4a44-a9ee-11ee1b338078', NOW(), 'Duplicate or unverifiable organization information')
ON DUPLICATE KEY UPDATE OrgName = VALUES(OrgName), ContactName = VALUES(ContactName),
ContactPhone = VALUES(ContactPhone), RequestedPlan = VALUES(RequestedPlan), Status = VALUES(Status),
ReviewedBy = VALUES(ReviewedBy), ReviewedAt = VALUES(ReviewedAt), RejectionReason = VALUES(RejectionReason);

COMMIT;

-- Verification: every seeded planogram must contain exactly four products.
SELECT s.OrgID, s.StoreCode, s.StoreName, p.Code AS PlanogramCode,
       COUNT(pp.PlanogramProductID) AS ProductCount
FROM store s
JOIN planogram p ON p.StoreID = s.StoreID AND p.Code LIKE 'SEED-%'
LEFT JOIN planogram_product pp ON pp.PlanogramID = p.PlanogramID
GROUP BY s.OrgID, s.StoreCode, s.StoreName, p.Code
ORDER BY s.OrgID, s.StoreCode;

SELECT OrgID, COUNT(*) AS OrganizationProductCount
FROM product
GROUP BY OrgID
ORDER BY OrgID;
