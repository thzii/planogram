package com.planogram.planogrambackend.organization;

import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationRegistration;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.entity.RegistrationStatus;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import com.planogram.planogrambackend.organization.repository.OrganizationRegistrationRepository;
import com.planogram.planogrambackend.organization.repository.OrganizationSpecifications;
import com.planogram.planogrambackend.organization.repository.OrganizationRegistrationSpecifications;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
class OrganizationPaginationTest {
    @Autowired EntityManager entities;
    @Autowired OrganizationRepository organizations;
    @Autowired OrganizationRegistrationRepository registrations;

    @Test
    void organizationStatusAndContactSearchAreAppliedInSql() {
        for (OrganizationStatus status : OrganizationStatus.values()) {
            Organization organization = new Organization(); organization.setOrgId(status.name());
            organization.setOrgName("Retail " + status); organization.setContactEmail("contact@example.test");
            organization.setStatus(status); entities.persist(organization);
        }
        StatusPageQuery query = new StatusPageQuery(); query.setStatus("suspended"); query.setSearch("CONTACT");
        query.validate();
        var result = organizations.findAll(OrganizationSpecifications.matching(query), query.toPageable("orgId", "orgName"));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(Organization::getStatus).containsExactly(OrganizationStatus.SUSPENDED);
    }

    @Test
    void registrationsUseTheirOwnStatusValuesAndReportFilteredCounts() {
        for (int index = 0; index < 5; index++) {
            OrganizationRegistration registration = new OrganizationRegistration();
            registration.setRegistrationId("r-" + index); registration.setOrgName("Retail " + index);
            registration.setContactName("Alex"); registration.setContactEmail(index + "@example.test");
            registration.setStatus(index % 2 == 0 ? RegistrationStatus.PENDING : RegistrationStatus.APPROVED);
            entities.persist(registration);
        }
        StatusPageQuery query = new StatusPageQuery(); query.setStatus("pending"); query.setSearch("alex"); query.setSize(2);
        query.validate();
        var result = registrations.findAll(OrganizationRegistrationSpecifications.matching(query),
                query.toPageable("registrationId", "orgName"));
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent()).hasSize(2).allMatch(row -> row.getStatus() == RegistrationStatus.PENDING);
        query.setStatus("ACTIVE");
        assertThatThrownBy(() -> OrganizationRegistrationSpecifications.matching(query)).isInstanceOf(ResponseStatusException.class);
    }
}
