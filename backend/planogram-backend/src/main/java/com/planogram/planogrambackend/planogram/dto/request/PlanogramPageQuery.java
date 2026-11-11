package com.planogram.planogrambackend.planogram.dto.request;

import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlanogramPageQuery extends StatusPageQuery {
    private String storeId = "";

    @Override
    public void validate() {
        super.validate();
        storeId = storeId == null ? "" : storeId.strip();
    }
}
