package com.planogram.planogrambackend.inspection.document.embedded;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SessionContext {
    @JsonProperty("orgID")
    @Field("OrgID")
    private String orgId;

    @JsonProperty("userID")
    @Field("UserID")
    private String userId;

    @JsonProperty("storeID")
    @Field("StoreID")
    private String storeId;

    @JsonProperty("planogramID")
    @Field("PlanogramID")
    private String planogramId;
}