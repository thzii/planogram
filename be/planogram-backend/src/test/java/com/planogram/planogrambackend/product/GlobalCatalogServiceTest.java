package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.mapper.BrandMapper;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.brand.service.BrandServiceImpl;
import com.planogram.planogrambackend.category.dto.request.CategoryRequest;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.mapper.CategoryMapper;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.category.service.CategoryServiceImpl;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GlobalCatalogServiceTest {

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void brandOperationsAreGlobalAndDoNotUseTenantContext() {
        TenantContext.setTenantId("org-a");
        BrandRepository repository = mock(BrandRepository.class);
        BrandServiceImpl service = new BrandServiceImpl(repository, Mappers.getMapper(BrandMapper.class));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        BrandRequest request = new BrandRequest();
        request.setBrandName(" Global Brand ");
        request.setDescription(" Description ");

        var created = service.createBrand(request);
        assertEquals("Global Brand", created.getBrandName());
        assertEquals("Description", created.getDescription());
        verify(repository).existsByBrandName("Global Brand");

        Brand brand = new Brand();
        brand.setBrandId(created.getBrandId());
        brand.setBrandName(created.getBrandName());
        when(repository.findByBrandId(created.getBrandId())).thenReturn(Optional.of(brand));
        when(repository.findAll()).thenReturn(List.of(brand));
        assertEquals(created.getBrandId(), service.getBrandById(created.getBrandId()).getBrandId());
        assertEquals(1, service.getAllBrands().size());
    }

    @Test
    void categoryOperationsAreGlobalAndEnforceGlobalNameUniqueness() {
        TenantContext.setTenantId("org-b");
        CategoryRepository repository = mock(CategoryRepository.class);
        CategoryServiceImpl service = new CategoryServiceImpl(repository, Mappers.getMapper(CategoryMapper.class));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        CategoryRequest request = new CategoryRequest();
        request.setCategoryName(" Global Category ");

        var created = service.createCategory(request);
        assertEquals("Global Category", created.getCategoryName());
        verify(repository).existsByCategoryName("Global Category");

        when(repository.existsByCategoryName("Global Category")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.createCategory(request));
    }

    @Test
    void globalUpdateUsesIdAndExcludesCurrentRecordFromDuplicateCheck() {
        BrandRepository repository = mock(BrandRepository.class);
        BrandServiceImpl service = new BrandServiceImpl(repository, Mappers.getMapper(BrandMapper.class));
        Brand brand = new Brand();
        brand.setBrandId("brand");
        brand.setBrandName("Old");
        when(repository.findByBrandId("brand")).thenReturn(Optional.of(brand));
        when(repository.save(brand)).thenReturn(brand);
        BrandRequest request = new BrandRequest();
        request.setBrandName("New");

        assertEquals("New", service.updateBrand("brand", request).getBrandName());
        verify(repository).existsByBrandNameAndBrandIdNot("New", "brand");
    }
}
