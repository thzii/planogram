package com.planogram.planogrambackend.audit.document;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.Date;
import java.util.Map;

@Document(collection = "SYSTEM_AUDIT_LOG")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SystemAuditLog {

    @Id
    private String id;

    @Field("ActionType")
    private String actionType;

    @Field("PerformedBy")
    private String performedBy;

    @Field("TargetEntity")
    private String targetEntity;

    @Field("PreviousState")
    private Map<String, Object> previousState;

    @Field("NewState")
    private Map<String, Object> newState;

    @Field("Timestamp")
    private Date timestamp;
}

