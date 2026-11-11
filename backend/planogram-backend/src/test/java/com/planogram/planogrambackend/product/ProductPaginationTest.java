package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.product.repository.ProductSpecifications;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
class ProductPaginationTest {
    @Autowired EntityManager entities;
    @Autowired ProductRepository products;

    @BeforeEach
    void setup() {
        for (int i = 0; i < 23; i++) persist("p-%02d".formatted(i), "org-a", "Coffee %02d".formatted(i), i % 2 == 0);
        persist("foreign", "org-b", "Coffee foreign", true);
        entities.flush();
    }

    private void persist(String id, String org, String name, boolean active) {
        Product product = new Product();
        product.setProductId(id);
        product.setOrgId(org);
        product.setSkuCode(id);
        product.setProductName(name);
        product.setIsActive(active);
        entities.persist(product);
    }

    private Page<Product> page(StatusPageQuery query) {
        query.validate();
        return products.findAll(ProductSpecifications.matching(query, "org-a"),
                query.toPageable("productId", "productName"));
    }

    @Test
    void countsAndSlicesOnlyCurrentOrganizationWithStableOrdering() {
        StatusPageQuery query = new StatusPageQuery();
        query.setPage(2); query.setSize(10); query.setSort("name");
        Page<Product> result = page(query);
        assertThat(result.getTotalElements()).isEqualTo(23);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.isLast()).isTrue();
        assertThat(result.getContent()).extracting(Product::getProductId)
                .containsExactly("p-20", "p-21", "p-22");
    }

    @Test
    void searchAndStatusAreAppliedBeforeCountingAndPaging() {
        StatusPageQuery query = new StatusPageQuery();
        query.setSearch(" coffee 1 "); query.setStatus(" active "); query.setSize(2);
        Page<Product> result = page(query);
        assertThat(result.getTotalElements()).isEqualTo(5);
        assertThat(result.getContent()).hasSize(2).allMatch(product -> product.getIsActive());
    }

    @Test
    void searchEscapesSqlWildcardsAndBackslashes() {
        persist("literal", "org-a", "100%_coffee", true);
        persist("slash", "org-a", "coffee\\bean", true);
        StatusPageQuery query = new StatusPageQuery(); query.setSearch("%_");
        assertThat(page(query).getContent()).extracting(Product::getProductId).containsExactly("literal");
        query.setSearch("\\");
        assertThat(page(query).getContent()).extracting(Product::getProductId).containsExactly("slash");
    }

    @Test
    void equalNamesUseIdAsStableTieBreakerAndEmptyPagesKeepTotals() {
        persist("same-b", "org-a", "Same name", true);
        persist("same-a", "org-a", "Same name", true);
        StatusPageQuery query = new StatusPageQuery();
        query.setSearch("same name"); query.setSort("name-desc"); query.setSize(1);
        assertThat(page(query).getContent()).extracting(Product::getProductId).containsExactly("same-a");
        query.setPage(1);
        assertThat(page(query).getContent()).extracting(Product::getProductId).containsExactly("same-b");
        query.setPage(20);
        assertThat(page(query).getContent()).isEmpty();
        assertThat(page(query).getTotalElements()).isEqualTo(2);
    }

    @Test
    void rejectsUnboundedAndMalformedQueries() {
        StatusPageQuery query = new StatusPageQuery(); query.setSize(101);
        assertThatThrownBy(() -> page(query)).isInstanceOf(ResponseStatusException.class);
        query.setSize(10); query.setPage(-1);
        assertThatThrownBy(() -> page(query)).isInstanceOf(ResponseStatusException.class);
        query.setPage(Integer.MAX_VALUE);
        assertThatThrownBy(() -> page(query)).isInstanceOf(ResponseStatusException.class);
        query.setPage(0); query.setSort("unsafe");
        assertThatThrownBy(() -> page(query)).isInstanceOf(ResponseStatusException.class);
        query.setSort("name"); query.setStatus("DRAFT"); query.setSearch("no results");
        assertThatThrownBy(() -> page(query)).isInstanceOf(ResponseStatusException.class);
    }
}
