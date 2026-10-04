package com.planogram.planogrambackend.audit.repository;

import com.planogram.planogrambackend.common.repository.BaseMongoRepository;import com.planogram.planogrambackend.audit.document.SystemAuditLog;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SystemAuditLogRepository extends BaseMongoRepository<SystemAuditLog, String> {
    List<SystemAuditLog> findByTargetEntity(String targetEntity);
}



