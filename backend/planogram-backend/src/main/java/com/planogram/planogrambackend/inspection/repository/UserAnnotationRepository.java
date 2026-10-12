package com.planogram.planogrambackend.inspection.repository;

import com.planogram.planogrambackend.common.repository.BaseMongoRepository;import com.planogram.planogrambackend.inspection.document.UserAnnotation;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserAnnotationRepository extends BaseMongoRepository<UserAnnotation, String> {
    List<UserAnnotation> findBySessionId(String sessionId);
    List<UserAnnotation> findByStatus(String status);
}



