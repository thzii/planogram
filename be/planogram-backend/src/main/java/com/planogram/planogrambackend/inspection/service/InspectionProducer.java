package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.dto.event.InspectionRequestEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${INSPECTION_KAFKA_TOPIC:retailvision.inspection.requests}")
    private String topic;

    public void sendAnalysisRequest(InspectionRequestEvent event) {

        log.info(
                "Bắn event vào Kafka - SessionID: {}",
                event.getSessionId()
        );

        kafkaTemplate.send(
                topic,
                event.getSessionId(),
                event
        );
    }
}
