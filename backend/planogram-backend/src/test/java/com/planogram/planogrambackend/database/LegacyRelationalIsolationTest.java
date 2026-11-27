package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LegacyRelationalIsolationTest {

    private static final List<Class<?>> ACTIVE_ENTITIES = List.of(
            Organization.class,
            Store.class,
            User.class,
            UserSession.class,
            UserStore.class,
            Brand.class,
            Category.class,
            Product.class,
            ProductImage.class,
            ProductImageEmbedding.class,
            Planogram.class,
            PlanogramProduct.class
    );

    @Test
    void runtimeJpaInventoryContainsOnlyCanonicalTables() {
        Set<String> mappedTables = ACTIVE_ENTITIES.stream()
                .peek(type -> assertNotNull(type.getAnnotation(Entity.class), type.getName()))
                .map(type -> type.getAnnotation(Table.class).name().replace("`", ""))
                .collect(Collectors.toSet());

        assertEquals(Set.of(
                "organization", "store", "user", "user_session", "user_store", "brand", "category",
                "product", "product_image", "product_image_embedding", "planogram",
                "planogram_product"), mappedTables);
        assertTrue(mappedTables.stream().noneMatch(name -> Set.of(
                "subcategory", "sub_category", "sub_categories", "competitor_product",
                "organization_competitor_product", "organization_usage").contains(name.toLowerCase())));
    }

    @Test
    void legacyModelsAndCompositeKeyAreNotPersistenceTypes() {
        for (String legacy : List.of(
                "com.planogram.planogrambackend.subcategory.entity.SubCategory",
                "com.planogram.planogrambackend.competitor.entity.CompetitorProduct",
                "com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProduct",
                "com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProductId")) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(legacy));
        }
        assertThrows(NoSuchFieldException.class, () -> Product.class.getDeclaredField("subCategory"));
        assertThrows(NoSuchFieldException.class, () -> Product.class.getDeclaredField("subCategoryId"));
    }

    @Test
    void obsoletePersistenceTypesAreAbsent() {
        for (String repository : List.of(
                "com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository",
                "com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository",
                "com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository",
                "com.planogram.planogrambackend.organization.repository.OrganizationUsageRepository",
                "com.planogram.planogrambackend.organization.entity.OrganizationUsage")) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(repository));
        }
    }

    @Test
    void mongoPlanogramCompetitorMetadataRemainsUsable() {
        PlanogramConfig config = new PlanogramConfig();
        config.setCompetitorProducts(List.of("competitor-a", "competitor-b"));
        assertEquals(List.of("competitor-a", "competitor-b"), config.getCompetitorProducts());
    }

    @Test
    void legacyRelationalApisFailExplicitlyInsteadOfQueryingMissingTables() {
        ResponseStatusException subCategory = assertThrows(ResponseStatusException.class,
                () -> new com.planogram.planogrambackend.common.compatibility.RetiredCatalogController().subcategories());
        ResponseStatusException competitor = assertThrows(ResponseStatusException.class,
                () -> new com.planogram.planogrambackend.common.compatibility.RetiredCatalogController().competitorReads());
        assertEquals(HttpStatus.GONE, subCategory.getStatusCode());
        assertEquals(HttpStatus.GONE, competitor.getStatusCode());
    }
}
