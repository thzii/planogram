package com.planogram.planogrambackend.inspection.document;

import com.planogram.planogrambackend.common.multitenancy.TenantAware;import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.Date;

@Document(collection = "USER_ANNOTATION")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserAnnotation implements TenantAware {

    @Id
    private String id;

    @Field("SessionID")
    private String sessionId;

    @Field("OrgID")
    private String orgId;

    @Field("AnnotatedBy")
    private String annotatedBy;

    @Field("BBox_X")
    private Integer bboxX;

    @Field("BBox_Y")
    private Integer bboxY;

    @Field("BBox_W")
    private Integer bboxW;

    @Field("BBox_H")
    private Integer bboxH;

    @Field("UserSuggested_ProductID")
    private String userSuggestedProductId;

    @Field("Status")
    private String status;

    @Field("ReviewedBy")
    private String reviewedBy;

    @Field("CreatedAt")
    private Date createdAt;

    @Field("UpdatedAt")
    private Date updatedAt;
}


