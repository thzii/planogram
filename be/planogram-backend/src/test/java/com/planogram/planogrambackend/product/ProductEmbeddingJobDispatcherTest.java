package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.dto.event.ProductEmbeddingRequestEvent;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.service.ProductEmbeddingJobDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductEmbeddingJobDispatcherTest {

    @Test
    void unavailableKafkaMarksStillProcessingJobFailed() {
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);
        ProductImageEmbeddingRepository embeddings = mock(ProductImageEmbeddingRepository.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        TransactionStatus transaction = mock(TransactionStatus.class);
        when(transactions.getTransaction(any(TransactionDefinition.class))).thenReturn(transaction);

        ProductImageEmbedding embedding = new ProductImageEmbedding();
        embedding.setEmbeddingId("embedding");
        embedding.setStatus(ProductImageEmbeddingStatus.PROCESSING);
        when(embeddings.findById("embedding")).thenReturn(Optional.of(embedding));
        CompletableFuture<SendResult<String, Object>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new IllegalStateException("Kafka unavailable"));
        when(kafka.send("embedding-topic", "embedding", event())).thenReturn(failed);

        ProductEmbeddingJobDispatcher dispatcher =
                new ProductEmbeddingJobDispatcher(kafka, embeddings, transactions);
        ReflectionTestUtils.setField(dispatcher, "topic", "embedding-topic");
        dispatcher.dispatchAfterCommit(event());

        assertEquals(ProductImageEmbeddingStatus.FAILED, embedding.getStatus());
        verify(embeddings).save(embedding);
        verify(transactions).commit(transaction);
    }

    private ProductEmbeddingRequestEvent event() {
        return ProductEmbeddingRequestEvent.builder()
                .embeddingId("embedding")
                .orgId("org-a")
                .productId("product")
                .productImageId("image")
                .imageUrl("/api/media/files/org-a/products/image.png")
                .modelName("dinov2_vits14")
                .modelVersion("main")
                .embeddingType("IMAGE_FEATURE")
                .preprocessingVersion("dinov2-default-224-v1")
                .vectorDimension(384)
                .build();
    }
}
