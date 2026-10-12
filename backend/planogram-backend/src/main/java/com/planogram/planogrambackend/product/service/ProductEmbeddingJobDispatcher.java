package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.event.ProductEmbeddingRequestEvent;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductEmbeddingJobDispatcher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProductImageEmbeddingRepository embeddingRepository;
    private final PlatformTransactionManager transactionManager;

    @Value("${EMBEDDING_KAFKA_TOPIC:retailvision.product-embedding.requests}")
    private String topic;

    public void dispatchAfterCommit(ProductEmbeddingRequestEvent event) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch(event);
                }
            });
        } else {
            dispatch(event);
        }
    }

    private void dispatch(ProductEmbeddingRequestEvent event) {
        try {
            kafkaTemplate.send(topic, event.getEmbeddingId(), event).whenComplete((result, error) -> {
                if (error != null) markDispatchFailed(event, error);
            });
        } catch (RuntimeException error) {
            markDispatchFailed(event, error);
        }
    }

    private void markDispatchFailed(ProductEmbeddingRequestEvent event, Throwable error) {
        log.error("Embedding job dispatch failed for embedding {}", event.getEmbeddingId(), error);
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                embeddingRepository.findById(event.getEmbeddingId()).ifPresent(embedding -> {
                    if (embedding.getStatus() == ProductImageEmbeddingStatus.PROCESSING) {
                        embedding.setStatus(ProductImageEmbeddingStatus.FAILED);
                        embeddingRepository.save(embedding);
                    }
                }));
    }
}
