package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PlanogramBlockServiceTest {

    private PlanogramRepository planograms;
    private PlanogramProductRepository blocks;
    private ProductRepository products;
    private PlanogramConfigRepository configs;
    private StoreAccessService access;
    private PlanogramServiceImpl service;
    private Store store;
    private Product product;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        planograms = mock(PlanogramRepository.class);
        blocks = mock(PlanogramProductRepository.class);
        configs = mock(PlanogramConfigRepository.class);
        products = mock(ProductRepository.class);
        access = mock(StoreAccessService.class);
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(access.currentUserId()).thenReturn("user-a");

        store = new Store();
        store.setStoreId("store-a");
        store.setOrgId("org-a");
        store.setIsActive(true);
        when(access.requireAccessibleStore("store-a", true)).thenReturn(store);

        product = new Product();
        product.setProductId("product-a");
        product.setOrgId("org-a");
        product.setIsActive(true);
        when(products.findByProductIdAndOrgId("product-a", "org-a")).thenReturn(Optional.of(product));
        when(planograms.save(any())).thenAnswer(call -> call.getArgument(0));
        when(blocks.save(any())).thenAnswer(call -> call.getArgument(0));
        when(configs.save(any())).thenAnswer(call -> call.getArgument(0));

        service = PlanogramTestServices.create(planograms,
                blocks,
                configs,
                Mappers.getMapper(PlanogramMapper.class),
                products,
                new ProductReferenceImageResponseMapper(),
                access);
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void sameSkuCanAppearInMultipleOrderedBlocksAndRows() {
        PlanogramRequest request = request(List.of(
                block("product-a", 1, 1, 2),
                block("product-a", 2, 2, 3)));

        service.createPlanogram(request);

        ArgumentCaptor<PlanogramProduct> captor = ArgumentCaptor.forClass(PlanogramProduct.class);
        verify(blocks, times(2)).save(captor.capture());
        List<PlanogramProduct> saved = captor.getAllValues();
        assertNotEquals(saved.get(0).getPlanogramProductId(), saved.get(1).getPlanogramProductId());
        assertEquals(List.of(1, 2), saved.stream().map(PlanogramProduct::getExpectedRow).toList());
        assertEquals(List.of(1, 2), saved.stream().map(PlanogramProduct::getExpectedOrder).toList());
        assertTrue(saved.stream().allMatch(value -> value.getProduct() == product));
        assertTrue(saved.stream().allMatch(value -> "user-a".equals(value.getCreatedBy())));
    }

    @Test
    void crossOrganizationProductAssignmentIsRejectedWithoutUnscopedLookup() {
        when(products.findByProductIdAndOrgId("foreign", "org-a")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class,
                () -> service.createPlanogram(request(List.of(block("foreign", 1, 1, 1)))));
        verify(products).findByProductIdAndOrgId("foreign", "org-a");
        verify(products, never()).findById(anyString());
        verify(planograms, never()).save(any());
    }

    @Test
    void planogramCodeIsUniqueWithinStoreNotOrganization() {
        PlanogramRequest request = request(List.of());
        when(planograms.existsByStoreStoreIdAndCode("store-a", "code")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.createPlanogram(request));

        Store second = new Store();
        second.setStoreId("store-b");
        second.setOrgId("org-a");
        second.setIsActive(true);
        when(access.requireAccessibleStore("store-b", true)).thenReturn(second);
        request.setStoreId("store-b");
        service.createPlanogram(request);
        verify(planograms).existsByStoreStoreIdAndCode("store-b", "code");
        verify(planograms).save(argThat(value -> "store-b".equals(value.getStoreId())));
    }

    @Test
    void dateRangeAndOneBasedNonOverlappingBlocksAreValidated() {
        PlanogramRequest missingStart = request(List.of());
        missingStart.setValidFrom(null);
        assertThrows(RuntimeException.class, () -> service.createPlanogram(missingStart));

        PlanogramRequest inverted = request(List.of());
        inverted.setValidTo(inverted.getValidFrom().minusDays(1));
        assertThrows(RuntimeException.class, () -> service.createPlanogram(inverted));

        PlanogramRequest zeroBased = request(List.of(block("product-a", 0, 1, 1)));
        assertThrows(RuntimeException.class, () -> service.createPlanogram(zeroBased));

        PlanogramRequest collision = request(List.of(
                block("product-a", 1, 1, 1), block("product-a", 1, 1, 2)));
        assertThrows(RuntimeException.class, () -> service.createPlanogram(collision));
    }

    @Test
    void competitorIdsRemainMongoMetadataWithoutRelationalLookup() {
        PlanogramRequest request = request(List.of());
        request.setCompetitorProducts(List.of("competitor-a", "competitor-b"));

        var response = service.createPlanogram(request);

        verify(configs).save(argThat(config ->
                List.of("competitor-a", "competitor-b").equals(config.getCompetitorProducts())));
        assertEquals(List.of("competitor-a", "competitor-b"), response.getCompetitorProducts().stream()
                .map(value -> value.getCompetitorProductId()).toList());
        assertTrue(response.getCompetitorProducts().stream()
                .allMatch(value -> value.getProductName() == null && value.getSkuCode() == null));
    }

    @Test
    void inactiveProductCannotBeAddedToANewPlanogram() {
        product.setIsActive(false);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.createPlanogram(request(List.of(block("product-a", 1, 1, 1))))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals("PRODUCT_INACTIVE", exception.getCode());
        verify(planograms, never()).save(any());
    }

    @Test
    void existingInactiveProductBlockCanBeRetainedDuringPlanogramEdit() {
        product.setIsActive(false);
        Planogram planogram = existingPlanogram();
        PlanogramProduct existingBlock = existingBlock(planogram);
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-a", "org-a"))
                .thenReturn(Optional.of(planogram));
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of(existingBlock));

        assertDoesNotThrow(() -> service.updatePlanogram(
                "planogram-a",
                request(List.of(block("product-a", 1, 1, 2)))
        ));

        verify(blocks).deleteAllByPlanogramPlanogramId("planogram-a");
        verify(blocks).save(argThat(value -> "product-a".equals(value.getProductId())));
    }

    @Test
    void planogramEditCannotAddAnotherOccurrenceOfInactiveProduct() {
        product.setIsActive(false);
        Planogram planogram = existingPlanogram();
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-a", "org-a"))
                .thenReturn(Optional.of(planogram));
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of(existingBlock(planogram)));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.updatePlanogram("planogram-a", request(List.of(
                        block("product-a", 1, 1, 1),
                        block("product-a", 1, 2, 1)
                )))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(blocks, never()).deleteAllByPlanogramPlanogramId(anyString());
    }

    private Planogram existingPlanogram() {
        Planogram value = new Planogram();
        value.setPlanogramId("planogram-a");
        value.setStore(store);
        value.setCode("code");
        value.setName("Planogram");
        value.setValidFrom(LocalDate.of(2026, 1, 1));
        value.setStatus(PlanogramStatus.DRAFT);
        value.setCreatedBy("user-a");
        return value;
    }

    private PlanogramProduct existingBlock(Planogram planogram) {
        PlanogramProduct value = new PlanogramProduct();
        value.setPlanogramProductId("block-a");
        value.setPlanogram(planogram);
        value.setProduct(product);
        value.setExpectedRow(1);
        value.setExpectedOrder(1);
        value.setExpectedQuantity(1);
        value.setCreatedBy("user-a");
        return value;
    }

    private PlanogramRequest request(List<PlanogramProductRequest> products) {
        PlanogramRequest request = new PlanogramRequest();
        request.setStoreId("store-a");
        request.setCode("code");
        request.setName("Planogram");
        request.setDescription("Canonical planogram");
        request.setValidFrom(LocalDate.of(2026, 1, 1));
        request.setStatus("DRAFT");
        PlanogramLayoutRequest layout = new PlanogramLayoutRequest();
        layout.setRows(2);
        layout.setColumns(3);
        request.setLayout(layout);
        request.setProducts(products);
        request.setCompetitorProducts(List.of());
        return request;
    }

    private PlanogramProductRequest block(String productId, int row, int order, int quantity) {
        PlanogramProductRequest block = new PlanogramProductRequest();
        block.setProductId(productId);
        block.setExpectedRow(row);
        block.setExpectedOrder(order);
        block.setExpectedQuantity(quantity);
        return block;
    }
}
