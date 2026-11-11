package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
@Import({PlanogramServiceImpl.class, com.planogram.planogrambackend.planogram.service.PlanogramResponseAssembler.class, com.planogram.planogrambackend.planogram.service.PlanogramLifecyclePolicy.class})
class PlanogramPaginationTest {
    @Autowired EntityManager entities;
    @Autowired PlanogramServiceImpl service;
    @MockitoBean StoreAccessService access;
    @MockitoBean PlanogramConfigRepository configs;
    @MockitoBean PlanogramProductRepository blocks;
    @MockitoBean PlanogramMapper mapper;
    @MockitoBean ProductReferenceImageResponseMapper images;

    @BeforeEach
    void setup() {
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(mapper.toResponse(any(Planogram.class), any())).thenAnswer(call -> {
            PlanogramResponse response = new PlanogramResponse();
            response.setPlanogramId(((Planogram) call.getArgument(0)).getPlanogramId());
            return response;
        });
        for (String id : List.of("assigned", "unassigned", "foreign")) {
            Store store = new Store(); store.setStoreId(id); store.setStoreCode(id); store.setStoreName(id);
            store.setOrgId(id.equals("foreign") ? "org-b" : "org-a"); entities.persist(store);
            Planogram planogram = new Planogram(); planogram.setPlanogramId(id); planogram.setStore(store);
            planogram.setCode(id); planogram.setName("Shelf " + id); planogram.setCreatedBy("admin");
            planogram.setValidFrom(LocalDate.of(2026, 1, 1)); entities.persist(planogram);
        }
        entities.flush();
    }

    @Test
    void adminPaginationRespectsTenantAndStatus() {
        when(access.hasOrganizationWideAccess()).thenReturn(true);
        PlanogramPageQuery query = new PlanogramPageQuery(); query.setSearch("Shelf"); query.setStatus("DRAFT");
        assertThat(service.getPlanogramsPage(query).totalElements()).isEqualTo(2);
        query.setStatus("ACTIVE");
        assertThat(service.getPlanogramsPage(query).totalElements()).isZero();
    }

    @Test
    void agentPaginationRespectsTenantAndAssignedStores() {
        when(access.getAccessibleStoreIds()).thenReturn(List.of("assigned", "foreign"));
        PlanogramPageQuery query = new PlanogramPageQuery();
        assertThat(service.getPlanogramsPage(query).content()).extracting(PlanogramResponse::getPlanogramId)
                .containsExactly("assigned");
        query.setStoreId(" assigned "); service.getPlanogramsPage(query);
        verify(access).requireVisibleStore("assigned");
    }

    @Test
    void unassignedAgentGetsNoRecordsAndCannotFilterByForbiddenStore() {
        when(access.getAccessibleStoreIds()).thenReturn(List.of());
        PlanogramPageQuery query = new PlanogramPageQuery();
        assertThat(service.getPlanogramsPage(query).totalElements()).isZero();
        verifyNoInteractions(mapper, configs, blocks);
        query.setStoreId("unassigned");
        when(access.requireVisibleStore("unassigned")).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> service.getPlanogramsPage(query)).isInstanceOf(ResponseStatusException.class);
    }
}
