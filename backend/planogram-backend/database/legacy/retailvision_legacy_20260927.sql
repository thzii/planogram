-- LEGACY DATA DUMP: this file does not represent the current schema.
-- Use backend/planogram-backend/database/schema.sql for a clean installation.
/*M!999999\- enable the sandbox mode */ 
-- MariaDB dump 10.19-12.3.2-MariaDB, for Win64 (AMD64)
--
-- Host: localhost    Database: retailvision_db
-- ------------------------------------------------------
-- Server version	12.3.2-MariaDB

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*M!100616 SET @OLD_NOTE_VERBOSITY=@@NOTE_VERBOSITY, NOTE_VERBOSITY=0 */;

--
-- Table structure for table `brand`
--

DROP TABLE IF EXISTS `brand`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `brand` (
  `BrandID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `BrandName` varchar(255) NOT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`BrandID`),
  UNIQUE KEY `UQ_Brand_Org_Name` (`OrgID`,`BrandName`),
  KEY `IDX_Brand_OrgID` (`OrgID`),
  CONSTRAINT `FK_Brand_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `brand`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `brand` WRITE;
/*!40000 ALTER TABLE `brand` DISABLE KEYS */;
INSERT INTO `brand` VALUES
('brand-demo-001','org-test-001','Demo Foods',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-demo-002','org-test-001','Demo Drinks',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-msn-001','org-masan-001','Chin-Su',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-msn-002','org-masan-001','Omachi',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-msn-003','org-masan-001','Kokomi',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-msn-004','org-masan-001','Nam Ngu',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-uni-001','org-unilever-001','Omo',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-uni-002','org-unilever-001','Comfort',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-uni-003','org-unilever-001','P/S',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-uni-004','org-unilever-001','Lifebuoy',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-vnm-001','org-vinamilk-001','Vinamilk',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-vnm-002','org-vinamilk-001','Probi',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-vnm-003','org-vinamilk-001','Sure Prevent',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('brand-vnm-004','org-vinamilk-001','Green Farm',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `brand` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `category`
--

DROP TABLE IF EXISTS `category`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `category` (
  `CategoryID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `CategoryName` varchar(255) NOT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`CategoryID`),
  UNIQUE KEY `UQ_Category_Org_Name` (`OrgID`,`CategoryName`),
  KEY `IDX_Category_OrgID` (`OrgID`),
  CONSTRAINT `FK_Category_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `category`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `category` WRITE;
/*!40000 ALTER TABLE `category` DISABLE KEYS */;
INSERT INTO `category` VALUES
('cat-demo-001','org-test-001','Snacks',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-demo-002','org-test-001','Drinks',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-msn-001','org-masan-001','Instant Noodles',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-msn-002','org-masan-001','Seasoning',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-msn-003','org-masan-001','Sauce',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-uni-001','org-unilever-001','Laundry',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-uni-002','org-unilever-001','Oral Care',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-uni-003','org-unilever-001','Personal Care',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-vnm-001','org-vinamilk-001','Milk',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-vnm-002','org-vinamilk-001','Yogurt',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('cat-vnm-003','org-vinamilk-001','Beverage',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `category` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `competitor_product`
--

DROP TABLE IF EXISTS `competitor_product`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `competitor_product` (
  `CompetitorProductID` varchar(36) NOT NULL,
  `SKUCode` varchar(100) NOT NULL,
  `ItemCode` varchar(100) DEFAULT NULL,
  `BrandName` varchar(255) NOT NULL,
  `CategoryName` varchar(255) DEFAULT NULL,
  `SubCategoryName` varchar(255) DEFAULT NULL,
  `ProductName` varchar(255) NOT NULL,
  `ReferenceImageURL` varchar(1000) DEFAULT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`CompetitorProductID`),
  UNIQUE KEY `UQ_CompetitorProduct_SKUCode` (`SKUCode`),
  KEY `IDX_CompetitorProduct_Brand` (`BrandName`),
  KEY `IDX_CompetitorProduct_Category` (`CategoryName`),
  KEY `IDX_CompetitorProduct_IsActive` (`IsActive`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competitor_product`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `competitor_product` WRITE;
/*!40000 ALTER TABLE `competitor_product` DISABLE KEYS */;
INSERT INTO `competitor_product` VALUES
('competitor-001','CaiLan_MiTom_75g','CL-MT-75','Cai Lan','Instant Noodles','Tom Flavor','Mì Tôm Cai Lan 75g',NULL,1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('competitor-002','HaoHao_MiTom_TomChuaCay','HH-MT-TCC','Hao Hao','Instant Noodles','Tom Flavor','Mì Hảo Hảo Tôm Chua Cay',NULL,1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('competitor-003','Omachi_MiBoHam','OM-MBH','Omachi','Instant Noodles','Beef Flavor','Mì Omachi Bò Hầm',NULL,1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('competitor-004','3Mien_MiTom','3M-MT','3 Mien','Instant Noodles','Tom Flavor','Mì 3 Miền Tôm',NULL,1,'2026-09-22 03:21:10','2026-09-22 03:21:10');
/*!40000 ALTER TABLE `competitor_product` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `organization`
--

DROP TABLE IF EXISTS `organization`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `organization` (
  `OrgID` varchar(36) NOT NULL,
  `OrgName` varchar(255) NOT NULL,
  `ContactEmail` varchar(255) DEFAULT NULL,
  `ContactPhone` varchar(50) DEFAULT NULL,
  `SubscriptionPlan` enum('TRIAL','PREMIUM') NOT NULL DEFAULT 'TRIAL',
  `Status` enum('ACTIVE','INACTIVE','SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`OrgID`),
  UNIQUE KEY `UQ_Organization_Name` (`OrgName`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `organization`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `organization` WRITE;
/*!40000 ALTER TABLE `organization` DISABLE KEYS */;
INSERT INTO `organization` VALUES
('org-masan-001','MASAN CONSUMER','admin@masan.local','0901000002','PREMIUM','ACTIVE','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-system-001','RetailVision System','system@retailvision.local','0900000000','PREMIUM','ACTIVE','2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-test-001','DEMO RETAIL','admin@demo.local','0901000004','TRIAL','ACTIVE','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-unilever-001','UNILEVER VIETNAM','admin@unilever.local','0901000003','PREMIUM','ACTIVE','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vifon-001','VIFON','admin@vifon.local','0900000001','PREMIUM','ACTIVE','2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vinamilk-001','VINAMILK','admin@vinamilk.local','0901000001','PREMIUM','ACTIVE','2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `organization` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `organization_competitor_product`
--

DROP TABLE IF EXISTS `organization_competitor_product`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `organization_competitor_product` (
  `OrgID` varchar(36) NOT NULL,
  `CompetitorProductID` varchar(36) NOT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`OrgID`,`CompetitorProductID`),
  KEY `IDX_OrganizationCompetitorProduct_CompetitorProductID` (`CompetitorProductID`),
  KEY `IDX_OrganizationCompetitorProduct_IsActive` (`OrgID`,`IsActive`),
  CONSTRAINT `FK_OrganizationCompetitorProduct_CompetitorProduct` FOREIGN KEY (`CompetitorProductID`) REFERENCES `competitor_product` (`CompetitorProductID`) ON DELETE CASCADE,
  CONSTRAINT `FK_OrganizationCompetitorProduct_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `organization_competitor_product`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `organization_competitor_product` WRITE;
/*!40000 ALTER TABLE `organization_competitor_product` DISABLE KEYS */;
INSERT INTO `organization_competitor_product` VALUES
('org-masan-001','competitor-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-masan-001','competitor-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-masan-001','competitor-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-test-001','competitor-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-test-001','competitor-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vifon-001','competitor-001',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vifon-001','competitor-002',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vifon-001','competitor-003',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vifon-001','competitor-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vinamilk-001','competitor-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vinamilk-001','competitor-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `organization_competitor_product` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `organization_store`
--

DROP TABLE IF EXISTS `organization_store`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `organization_store` (
  `OrgID` varchar(36) NOT NULL,
  `StoreID` varchar(36) NOT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`OrgID`,`StoreID`),
  KEY `IDX_OrganizationStore_StoreID` (`StoreID`),
  CONSTRAINT `FK_OrganizationStore_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE,
  CONSTRAINT `FK_OrganizationStore_Store` FOREIGN KEY (`StoreID`) REFERENCES `store` (`StoreID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `organization_store`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `organization_store` WRITE;
/*!40000 ALTER TABLE `organization_store` DISABLE KEYS */;
INSERT INTO `organization_store` VALUES
('org-masan-001','store-msn-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-masan-001','store-msn-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-test-001','store-demo-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-test-001','store-demo-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-unilever-001','store-uni-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-unilever-001','store-uni-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vifon-001','store-001',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vifon-001','store-002',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vifon-001','store-003',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('org-vinamilk-001','store-vnm-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('org-vinamilk-001','store-vnm-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `organization_store` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `organization_usage`
--

DROP TABLE IF EXISTS `organization_usage`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `organization_usage` (
  `UsageID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `BillingMonth` char(7) NOT NULL,
  `TotalSessionsProcessed` int(11) NOT NULL DEFAULT 0,
  `TotalApiCalls` int(11) NOT NULL DEFAULT 0,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`UsageID`),
  UNIQUE KEY `UQ_OrganizationUsage_Month` (`OrgID`,`BillingMonth`),
  KEY `IDX_OrganizationUsage_OrgID` (`OrgID`),
  CONSTRAINT `FK_OrganizationUsage_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `organization_usage`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `organization_usage` WRITE;
/*!40000 ALTER TABLE `organization_usage` DISABLE KEYS */;
INSERT INTO `organization_usage` VALUES
('usage-demo-2026-09','org-test-001','2026-09',8,25,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('usage-msn-2026-09','org-masan-001','2026-09',52,190,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('usage-uni-2026-09','org-unilever-001','2026-09',28,95,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('usage-vifon-2026-09','org-vifon-001','2026-09',0,0,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('usage-vnm-2026-09','org-vinamilk-001','2026-09',35,120,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `organization_usage` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `planogram`
--

DROP TABLE IF EXISTS `planogram`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `planogram` (
  `PlanogramID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `StoreID` varchar(36) NOT NULL,
  `BrandID` varchar(36) DEFAULT NULL,
  `Code` varchar(100) NOT NULL,
  `Name` varchar(255) NOT NULL,
  `ZoneCode` varchar(100) DEFAULT NULL,
  `ZoneName` varchar(255) DEFAULT NULL,
  `ValidFrom` date DEFAULT NULL,
  `ValidTo` date DEFAULT NULL,
  `Status` enum('DRAFT','ACTIVE','INACTIVE','EXPIRED') NOT NULL DEFAULT 'DRAFT',
  `CreatedBy` varchar(36) NOT NULL,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`PlanogramID`),
  UNIQUE KEY `UQ_Planogram_Org_Code` (`OrgID`,`Code`),
  KEY `IDX_Planogram_OrgID` (`OrgID`),
  KEY `IDX_Planogram_StoreID` (`StoreID`),
  KEY `IDX_Planogram_BrandID` (`BrandID`),
  KEY `IDX_Planogram_CreatedBy` (`CreatedBy`),
  KEY `IDX_Planogram_Org_Status` (`OrgID`,`Status`),
  CONSTRAINT `FK_Planogram_Brand` FOREIGN KEY (`BrandID`) REFERENCES `brand` (`BrandID`) ON DELETE SET NULL,
  CONSTRAINT `FK_Planogram_CreatedBy` FOREIGN KEY (`CreatedBy`) REFERENCES `user` (`UserID`),
  CONSTRAINT `FK_Planogram_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE,
  CONSTRAINT `FK_Planogram_Store` FOREIGN KEY (`StoreID`) REFERENCES `store` (`StoreID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `planogram`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `planogram` WRITE;
/*!40000 ALTER TABLE `planogram` DISABLE KEYS */;
INSERT INTO `planogram` VALUES
('plg-demo-001','org-test-001','store-demo-001','brand-demo-001','DEMO-SNACK-001','Demo Snack Shelf','ZONE-SNACK','Snack Section','2026-09-01','2026-12-31','ACTIVE','user-demo-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-msn-001','org-masan-001','store-msn-001','brand-msn-002','MSN-OMACHI-001','Omachi Noodle Shelf','ZONE-NOODLE','Instant Noodle Section','2026-09-01','2026-12-31','ACTIVE','user-msn-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-msn-002','org-masan-001','store-msn-002','brand-msn-001','MSN-CHINSU-001','Chin-Su Sauce Shelf','ZONE-SAUCE','Sauce Section','2026-09-01','2026-12-31','DRAFT','user-msn-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-uni-001','org-unilever-001','store-uni-001','brand-uni-001','UNI-OMO-001','Omo Detergent Shelf','ZONE-LAUNDRY','Laundry Section','2026-09-01','2026-12-31','ACTIVE','user-uni-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-uni-002','org-unilever-001','store-uni-002','brand-uni-003','UNI-PS-001','P/S Toothpaste Shelf','ZONE-ORAL','Oral Care Section','2026-09-01','2026-12-31','ACTIVE','user-uni-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-vnm-001','org-vinamilk-001','store-vnm-001','brand-vnm-001','VNM-MILK-001','Vinamilk Milk Shelf','ZONE-MILK','Milk Section','2026-09-01','2026-12-31','ACTIVE','user-vnm-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('plg-vnm-002','org-vinamilk-001','store-vnm-002','brand-vnm-002','VNM-YOGURT-001','Probi Yogurt Shelf','ZONE-YOGURT','Yogurt Section','2026-09-01','2026-12-31','ACTIVE','user-vnm-admin-001','2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `planogram` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `planogram_product`
--

DROP TABLE IF EXISTS `planogram_product`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `planogram_product` (
  `PlanogramProductID` varchar(36) NOT NULL,
  `PlanogramID` varchar(36) NOT NULL,
  `ProductID` varchar(36) NOT NULL,
  `ExpectedQuantity` int(11) DEFAULT NULL,
  `ExpectedRow` int(11) DEFAULT NULL,
  `ExpectedOrder` int(11) DEFAULT NULL,
  `ExpectedPosition` varchar(100) DEFAULT NULL,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`PlanogramProductID`),
  UNIQUE KEY `UQ_Planogram_Product` (`PlanogramID`,`ProductID`),
  KEY `IDX_PlanogramProduct_PlanogramID` (`PlanogramID`),
  KEY `IDX_PlanogramProduct_ProductID` (`ProductID`),
  CONSTRAINT `FK_PlanogramProduct_Planogram` FOREIGN KEY (`PlanogramID`) REFERENCES `planogram` (`PlanogramID`) ON DELETE CASCADE,
  CONSTRAINT `FK_PlanogramProduct_Product` FOREIGN KEY (`ProductID`) REFERENCES `product` (`ProductID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `planogram_product`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `planogram_product` WRITE;
/*!40000 ALTER TABLE `planogram_product` DISABLE KEYS */;
INSERT INTO `planogram_product` VALUES
('pp-demo-001','plg-demo-001','prod-demo-001',10,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-demo-002','plg-demo-001','prod-demo-002',10,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-demo-003','plg-demo-001','prod-demo-003',8,2,1,'R2-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-demo-004','plg-demo-001','prod-demo-004',8,2,2,'R2-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-demo-005','plg-demo-001','prod-demo-005',8,2,3,'R2-C3','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-msn-001','plg-msn-001','prod-msn-001',12,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-msn-002','plg-msn-001','prod-msn-002',12,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-msn-003','plg-msn-001','prod-msn-003',15,1,3,'R1-C3','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-msn-004','plg-msn-002','prod-msn-004',8,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-msn-005','plg-msn-002','prod-msn-005',6,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-001','plg-uni-001','prod-uni-001',8,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-002','plg-uni-001','prod-uni-002',8,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-003','plg-uni-001','prod-uni-003',6,2,1,'R2-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-004','plg-uni-001','prod-uni-004',6,2,2,'R2-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-005','plg-uni-002','prod-uni-005',10,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-006','plg-uni-002','prod-uni-006',10,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-uni-007','plg-uni-002','prod-uni-007',6,2,1,'R2-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-001','plg-vnm-001','prod-vnm-001',12,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-002','plg-vnm-001','prod-vnm-002',12,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-003','plg-vnm-001','prod-vnm-003',10,1,3,'R1-C3','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-004','plg-vnm-001','prod-vnm-007',8,2,1,'R2-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-005','plg-vnm-001','prod-vnm-008',6,2,2,'R2-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-006','plg-vnm-002','prod-vnm-004',8,1,1,'R1-C1','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-007','plg-vnm-002','prod-vnm-005',8,1,2,'R1-C2','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('pp-vnm-008','plg-vnm-002','prod-vnm-006',6,2,1,'R2-C1','2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `planogram_product` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `product`
--

DROP TABLE IF EXISTS `product`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `product` (
  `ProductID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `SKU_Code` varchar(100) NOT NULL,
  `Item_Code` varchar(100) DEFAULT NULL,
  `ProductName` varchar(255) NOT NULL,
  `ReferenceImageUrl` varchar(1000) DEFAULT NULL,
  `BrandID` varchar(36) NOT NULL,
  `CategoryID` varchar(36) NOT NULL,
  `SubCategoryID` varchar(36) DEFAULT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`ProductID`),
  UNIQUE KEY `UQ_Product_Org_SKU` (`OrgID`,`SKU_Code`),
  KEY `IDX_Product_OrgID` (`OrgID`),
  KEY `IDX_Product_BrandID` (`BrandID`),
  KEY `IDX_Product_CategoryID` (`CategoryID`),
  KEY `IDX_Product_SubCategoryID` (`SubCategoryID`),
  KEY `IDX_Product_Org_Brand` (`OrgID`,`BrandID`),
  KEY `IDX_Product_Org_Category` (`OrgID`,`CategoryID`),
  CONSTRAINT `FK_Product_Brand` FOREIGN KEY (`BrandID`) REFERENCES `brand` (`BrandID`),
  CONSTRAINT `FK_Product_Category` FOREIGN KEY (`CategoryID`) REFERENCES `category` (`CategoryID`),
  CONSTRAINT `FK_Product_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE,
  CONSTRAINT `FK_Product_SubCategory` FOREIGN KEY (`SubCategoryID`) REFERENCES `subcategory` (`SubCategoryID`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `product`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `product` WRITE;
/*!40000 ALTER TABLE `product` DISABLE KEYS */;
INSERT INTO `product` VALUES
('prod-demo-001','org-test-001','DEMO-CHIPS-50','D-001','Demo Potato Chips Original 50g',NULL,'brand-demo-001','cat-demo-001','sub-demo-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-demo-002','org-test-001','DEMO-CHIPS-100','D-002','Demo Potato Chips BBQ 100g',NULL,'brand-demo-001','cat-demo-001','sub-demo-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-demo-003','org-test-001','DEMO-BISCUIT-80','D-003','Demo Chocolate Biscuit 80g',NULL,'brand-demo-001','cat-demo-001','sub-demo-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-demo-004','org-test-001','DEMO-COLA-330','D-004','Demo Cola 330ml',NULL,'brand-demo-002','cat-demo-002','sub-demo-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-demo-005','org-test-001','DEMO-LEMON-330','D-005','Demo Lemon Soda 330ml',NULL,'brand-demo-002','cat-demo-002','sub-demo-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-001','org-masan-001','OMACHI-BEEF-90','OM-001','Omachi Beef Stew 90g',NULL,'brand-msn-002','cat-msn-001','sub-msn-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-002','org-masan-001','OMACHI-POTATO-90','OM-002','Omachi Potato Noodle 90g',NULL,'brand-msn-002','cat-msn-001','sub-msn-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-003','org-masan-001','KOKOMI-TOM-65','KK-001','Kokomi Shrimp Noodles 65g',NULL,'brand-msn-003','cat-msn-001','sub-msn-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-004','org-masan-001','CHINSU-CHILI-250','CS-001','Chin-Su Chili Sauce 250g',NULL,'brand-msn-001','cat-msn-003','sub-msn-005',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-005','org-masan-001','CHINSU-CHILI-500','CS-002','Chin-Su Chili Sauce 500g',NULL,'brand-msn-001','cat-msn-003','sub-msn-005',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-006','org-masan-001','NAMNGU-FISH-500','NN-001','Nam Ngu Fish Sauce 500ml',NULL,'brand-msn-004','cat-msn-002','sub-msn-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-msn-007','org-masan-001','NAMNGU-FISH-750','NN-002','Nam Ngu Fish Sauce 750ml',NULL,'brand-msn-004','cat-msn-002','sub-msn-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-001','org-unilever-001','OMO-LIQUID-2L','OMO-001','Omo Matic Liquid Detergent 2L',NULL,'brand-uni-001','cat-uni-001','sub-uni-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-002','org-unilever-001','OMO-LIQUID-3L','OMO-002','Omo Matic Liquid Detergent 3L',NULL,'brand-uni-001','cat-uni-001','sub-uni-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-003','org-unilever-001','OMO-POWDER-3KG','OMO-003','Omo Detergent Powder 3kg',NULL,'brand-uni-001','cat-uni-001','sub-uni-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-004','org-unilever-001','COMFORT-BLUE-800','COM-001','Comfort Blue Fabric Softener 800ml',NULL,'brand-uni-002','cat-uni-001','sub-uni-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-005','org-unilever-001','PS-WHITE-100','PS-001','P/S White Toothpaste 100g',NULL,'brand-uni-003','cat-uni-002','sub-uni-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-006','org-unilever-001','PS-MUOI-100','PS-002','P/S Salt Toothpaste 100g',NULL,'brand-uni-003','cat-uni-002','sub-uni-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-uni-007','org-unilever-001','LIFEBUOY-RED-250','LB-001','Lifebuoy Red Body Wash 250ml',NULL,'brand-uni-004','cat-uni-003','sub-uni-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-001','org-vinamilk-001','VNM-FRESH-180','VNM-001','Vinamilk Fresh Milk 180ml',NULL,'brand-vnm-001','cat-vnm-001','sub-vnm-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-002','org-vinamilk-001','VNM-FRESH-110','VNM-002','Vinamilk Fresh Milk 110ml',NULL,'brand-vnm-001','cat-vnm-001','sub-vnm-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-003','org-vinamilk-001','VNM-UHT-180','VNM-003','Vinamilk UHT Milk 180ml',NULL,'brand-vnm-001','cat-vnm-001','sub-vnm-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-004','org-vinamilk-001','PROBI-STRAW-130','PROBI-001','Probi Strawberry Yogurt 130ml',NULL,'brand-vnm-002','cat-vnm-002','sub-vnm-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-005','org-vinamilk-001','PROBI-ORIGINAL-130','PROBI-002','Probi Original Yogurt 130ml',NULL,'brand-vnm-002','cat-vnm-002','sub-vnm-003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-006','org-vinamilk-001','VNM-YOGURT-100','VNM-004','Vinamilk Natural Yogurt 100g',NULL,'brand-vnm-001','cat-vnm-002','sub-vnm-004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-007','org-vinamilk-001','GREENFARM-180','GF-001','Green Farm Fresh Milk 180ml',NULL,'brand-vnm-004','cat-vnm-001','sub-vnm-001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('prod-vnm-008','org-vinamilk-001','SUREPREVENT-900','SP-001','Sure Prevent Milk 900g',NULL,'brand-vnm-003','cat-vnm-001','sub-vnm-002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `product` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `store`
--

DROP TABLE IF EXISTS `store`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `store` (
  `StoreID` varchar(36) NOT NULL,
  `StoreCode` varchar(100) NOT NULL,
  `StoreName` varchar(255) NOT NULL,
  `StoreType` varchar(100) DEFAULT NULL,
  `Address` varchar(500) DEFAULT NULL,
  `Region` varchar(255) DEFAULT NULL,
  `GPS_Lat` decimal(10,7) DEFAULT NULL,
  `GPS_Long` decimal(10,7) DEFAULT NULL,
  `OwnerName` varchar(255) DEFAULT NULL,
  `OwnerPhone` varchar(50) DEFAULT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`StoreID`),
  UNIQUE KEY `UQ_Store_Code` (`StoreCode`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `store`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `store` WRITE;
/*!40000 ALTER TABLE `store` DISABLE KEYS */;
INSERT INTO `store` VALUES
('store-001','WINMART-001','WinMart Nguyễn Trãi','SUPERMARKET','123 Nguyễn Trãi, Quận 1, TP.HCM','HCMC',10.7712345,106.6987654,'Nguyen Van A','0911000001',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('store-002','WINMART-002','WinMart Cách Mạng Tháng 8','SUPERMARKET','456 Cách Mạng Tháng 8, Quận 3, TP.HCM','HCMC',10.7756789,106.6843210,'Tran Thi B','0911000002',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('store-003','COOPMART-001','Co.opmart Nguyễn Đình Chiểu','SUPERMARKET','789 Nguyễn Đình Chiểu, Quận 3, TP.HCM','HCMC',10.7823456,106.6912345,'Le Van C','0911000003',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('store-004','BHX-001','Bách Hóa Xanh Lê Văn Sỹ','CONVENIENCE_STORE','321 Lê Văn Sỹ, Quận 3, TP.HCM','HCMC',10.7890123,106.6789012,'Pham Van D','0911000004',1,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('store-demo-001','DEMO-001','Demo Supermarket District 1','SUPERMARKET','10 Lê Lợi, Quận 1, TP.HCM','HCMC',10.7734567,106.7001234,'Demo Owner','0912000007',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-demo-002','DEMO-002','Demo Convenience Store','CONVENIENCE_STORE','20 Nguyễn Huệ, Quận 1, TP.HCM','HCMC',10.7745678,106.7034567,'Demo Owner 2','0912000008',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-msn-001','MSN-WM-001','Masan Mart Quận 1','SUPERMARKET','88 Hai Bà Trưng, Quận 1, TP.HCM','HCMC',10.7765432,106.7032109,'Pham Van Masan','0912000003',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-msn-002','MSN-WM-002','Masan Mart Thủ Đức','SUPERMARKET','100 Võ Văn Ngân, TP Thủ Đức, TP.HCM','HCMC',10.8487654,106.7712345,'Le Van Consumer','0912000004',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-uni-001','UNI-WM-001','Unilever Mart Bình Thạnh','SUPERMARKET','50 Xô Viết Nghệ Tĩnh, Bình Thạnh, TP.HCM','HCMC',10.8023456,106.7109876,'Nguyen Van Uni','0912000005',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-uni-002','UNI-BHX-001','Unilever Store Phú Nhuận','CONVENIENCE_STORE','90 Phan Đình Phùng, Phú Nhuận, TP.HCM','HCMC',10.7998765,106.6812345,'Tran Thi Lan','0912000006',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-vnm-001','VNM-WM-001','Vinamilk Store Nguyễn Trãi','SUPERMARKET','123 Nguyễn Trãi, Quận 1, TP.HCM','HCMC',10.7712345,106.6987654,'Nguyen Van Vin','0912000001',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('store-vnm-002','VNM-WM-002','Vinamilk Store Lê Văn Sỹ','SUPERMARKET','200 Lê Văn Sỹ, Quận 3, TP.HCM','HCMC',10.7890123,106.6789012,'Tran Thi Milk','0912000002',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `store` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `subcategory`
--

DROP TABLE IF EXISTS `subcategory`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `subcategory` (
  `SubCategoryID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `CategoryID` varchar(36) NOT NULL,
  `SubCategoryName` varchar(255) NOT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`SubCategoryID`),
  UNIQUE KEY `UQ_SubCategory_Org_Category_Name` (`OrgID`,`CategoryID`,`SubCategoryName`),
  KEY `IDX_SubCategory_OrgID` (`OrgID`),
  KEY `IDX_SubCategory_CategoryID` (`CategoryID`),
  CONSTRAINT `FK_SubCategory_Category` FOREIGN KEY (`CategoryID`) REFERENCES `category` (`CategoryID`),
  CONSTRAINT `FK_SubCategory_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `subcategory`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `subcategory` WRITE;
/*!40000 ALTER TABLE `subcategory` DISABLE KEYS */;
INSERT INTO `subcategory` VALUES
('sub-demo-001','org-test-001','cat-demo-001','Potato Chips',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-demo-002','org-test-001','cat-demo-001','Biscuits',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-demo-003','org-test-001','cat-demo-002','Soft Drink',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-msn-001','org-masan-001','cat-msn-001','Instant Noodles',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-msn-002','org-masan-001','cat-msn-001','Instant Pho',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-msn-003','org-masan-001','cat-msn-002','Soy Sauce',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-msn-004','org-masan-001','cat-msn-002','Fish Sauce',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-msn-005','org-masan-001','cat-msn-003','Chili Sauce',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-uni-001','org-unilever-001','cat-uni-001','Liquid Detergent',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-uni-002','org-unilever-001','cat-uni-001','Detergent Powder',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-uni-003','org-unilever-001','cat-uni-002','Toothpaste',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-uni-004','org-unilever-001','cat-uni-003','Body Wash',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-vnm-001','org-vinamilk-001','cat-vnm-001','Fresh Milk',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-vnm-002','org-vinamilk-001','cat-vnm-001','UHT Milk',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-vnm-003','org-vinamilk-001','cat-vnm-002','Drinking Yogurt',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-vnm-004','org-vinamilk-001','cat-vnm-002','Cup Yogurt',1,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('sub-vnm-005','org-vinamilk-001','cat-vnm-003','Milk Tea',1,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `subcategory` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Table structure for table `user`
--

DROP TABLE IF EXISTS `user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8mb4 */;
CREATE TABLE `user` (
  `UserID` varchar(36) NOT NULL,
  `OrgID` varchar(36) NOT NULL,
  `Role` enum('SYSTEM_ADMIN','FIELD_AGENT','ADMIN','SALES_MANAGER','TRIAL_USER') NOT NULL,
  `Username` varchar(100) NOT NULL,
  `PasswordHash` varchar(255) NOT NULL,
  `FullName` varchar(255) DEFAULT NULL,
  `Email` varchar(255) DEFAULT NULL,
  `Phone` varchar(50) DEFAULT NULL,
  `LastLoginAt` timestamp NULL DEFAULT NULL,
  `IsActive` tinyint(1) NOT NULL DEFAULT 1,
  `RefreshToken` varchar(500) DEFAULT NULL,
  `RefreshTokenExpiry` timestamp NULL DEFAULT NULL,
  `CreatedAt` timestamp NOT NULL DEFAULT current_timestamp(),
  `UpdatedAt` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`UserID`),
  UNIQUE KEY `UQ_User_Username` (`Username`),
  KEY `IDX_User_OrgID` (`OrgID`),
  KEY `IDX_User_Org_Role` (`OrgID`,`Role`),
  CONSTRAINT `FK_User_Organization` FOREIGN KEY (`OrgID`) REFERENCES `organization` (`OrgID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user`
--

SET @OLD_AUTOCOMMIT=@@AUTOCOMMIT, @@AUTOCOMMIT=0;
LOCK TABLES `user` WRITE;
/*!40000 ALTER TABLE `user` DISABLE KEYS */;
INSERT INTO `user` VALUES
('user-demo-admin-001','org-test-001','ADMIN','demo.admin','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Demo Administrator','admin@demo.local','0903000007',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-msn-admin-001','org-masan-001','ADMIN','masan.admin','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Masan Administrator','admin@masan.local','0903000003',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-msn-sales-001','org-masan-001','SALES_MANAGER','masan.sales','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Masan Sales Manager','sales@masan.local','0903000004',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-system-admin-001','org-system-001','SYSTEM_ADMIN','system.admin','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','System Administrator','system.admin@retailvision.local','0900000010','2026-09-22 03:47:00',1,'05aed7d1-6056-405f-8920-8ffe9311e3d1','2026-09-29 03:47:00','2026-09-22 03:21:10','2026-09-22 03:21:10'),
('user-uni-admin-001','org-unilever-001','ADMIN','unilever.admin','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Unilever Administrator','admin@unilever.local','0903000005',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-uni-field-001','org-unilever-001','FIELD_AGENT','unilever.field','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Unilever Field Agent','field@unilever.local','0903000006',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-vifon-admin-001','org-vifon-001','ADMIN','admin.test','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','VIFON Administrator','admin@vifon.local','0900000011','2026-09-25 02:17:26',1,NULL,NULL,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('user-vifon-field-001','org-vifon-001','FIELD_AGENT','field.test','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','VIFON Field Agent','field@vifon.local','0900000012',NULL,1,NULL,NULL,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('user-vifon-sales-001','org-vifon-001','SALES_MANAGER','sales.test','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','VIFON Sales Manager','sales@vifon.local','0900000013',NULL,1,NULL,NULL,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('user-vifon-trial-001','org-vifon-001','TRIAL_USER','trial.test','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','VIFON Trial User','trial@vifon.local','0900000014',NULL,1,NULL,NULL,'2026-09-22 03:21:10','2026-09-22 03:21:10'),
('user-vnm-admin-001','org-vinamilk-001','ADMIN','vinamilk.admin','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Vinamilk Administrator','admin@vinamilk.local','0903000001','2026-09-25 02:23:28',1,'c99e2cd9-acaa-425d-81db-7088d1f2039d','2026-10-02 02:24:53','2026-09-25 02:22:36','2026-09-25 02:22:36'),
('user-vnm-field-001','org-vinamilk-001','FIELD_AGENT','vinamilk.field','$2a$10$C8xyYKMxfDZ8/6SSFb6CLeoucdVC7JUCLRzE64BZMrH6gBSEQLN36','Vinamilk Field Agent','field@vinamilk.local','0903000002',NULL,1,NULL,NULL,'2026-09-25 02:22:36','2026-09-25 02:22:36');
/*!40000 ALTER TABLE `user` ENABLE KEYS */;
UNLOCK TABLES;
COMMIT;
SET AUTOCOMMIT=@OLD_AUTOCOMMIT;

--
-- Dumping routines for database 'retailvision_db'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*M!100616 SET NOTE_VERBOSITY=@OLD_NOTE_VERBOSITY */;

-- Dump completed on 2026-09-27 16:18:44
