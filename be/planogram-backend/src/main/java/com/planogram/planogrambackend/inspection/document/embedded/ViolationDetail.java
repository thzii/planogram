package com.planogram.planogrambackend.inspection.document.embedded;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ViolationDetail {
    @Field("IssueType")
    private String issueType;

    @Field("IssueDescription")
    private String issueDescription;

    @Field("CausedBy_ObjectID")
    private String causedByObjectId;
}

