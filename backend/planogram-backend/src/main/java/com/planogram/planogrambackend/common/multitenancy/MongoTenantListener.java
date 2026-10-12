package com.planogram.planogrambackend.common.multitenancy;

import com.planogram.planogrambackend.common.multitenancy.TenantAware;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertEvent;
import org.springframework.stereotype.Component;

@Component
public class MongoTenantListener extends AbstractMongoEventListener<Object> {

    @Override
    public void onBeforeConvert(BeforeConvertEvent<Object> event) {
        Object source = event.getSource();
        if (source instanceof TenantAware tenantAware) {
            if (tenantAware.getOrgId() == null) {
                tenantAware.setOrgId(TenantContext.getTenantId());
            }
        }
    }
}


