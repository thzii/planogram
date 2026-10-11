package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.competitor.entity.CompetitorProduct;
import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProduct;
import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProductId;
import com.planogram.planogrambackend.competitor.service.CompetitorProductServiceImpl;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationUsage;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import com.planogram.planogrambackend.subcategory.service.SubCategoryServiceImpl;
import jakarta.persistence.Embeddable;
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
        for (Class<?> legacy : List.of(SubCategory.class, CompetitorProduct.class,
                OrganizationCompetitorProduct.class, OrganizationUsage.class)) {
            assertNull(legacy.getAnnotation(Entity.class), legacy.getName());
            assertNull(legacy.getAnnotation(Table.class), legacy.getName());
        }
        assertNull(OrganizationCompetitorProductId.class.getAnnotation(Embeddable.class));
        assertThrows(NoSuchFieldException.class, () -> Product.class.getDeclaredField("subCategory"));
        assertThrows(NoSuchFieldException.class, () -> Product.class.getDeclaredField("subCategoryId"));
    }

    @Test
    void obsoleteJpaRepositoriesAreAbsent() {
        for (String repository : List.of(
                "com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository",
                "com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository",
                "com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository",
                "com.planogram.planogrambackend.organization.repository.OrganizationUsageRepository")) {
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
                () -> new SubCategoryServiceImpl().getSubCategoryById("legacy"));
        ResponseStatusException competitor = assertThrows(ResponseStatusException.class,
                () -> new CompetitorProductServiceImpl().getCompetitorProductById("legacy"));
        assertEquals(HttpStatus.GONE, subCategory.getStatusCode());
        assertEquals(HttpStatus.GONE, competitor.getStatusCode());
    }
}
