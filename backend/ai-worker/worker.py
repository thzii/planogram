"""Kafka consumer: delivery, callbacks and explicit offset commits."""

import json
import time
import traceback

from kafka import KafkaConsumer
from kafka.structs import OffsetAndMetadata, TopicPartition

from backend_client import report_result
from core.config import config
from core.pipeline import AnalysisPipeline
from detector.yolo_detector import YOLODetector
from handlers.embedding import process_embedding_event
from handlers.inspection import analyze_inspection_event
from matcher.cosine_matcher import CosineMatcher
from recognizer.simgcd_rpc_recognizer import SimGCDRPCRecognizer


def run_worker():
    print("Initializing AI Pipeline models...")
    detector = YOLODetector()
    detector.load_model()

    recognizer = SimGCDRPCRecognizer(
        config.RECOGNIZER_ARTIFACT_DIR, batch_size=config.RECOGNIZER_BATCH_SIZE
    )
    recognizer.load_model()

    matcher = CosineMatcher()

    pipeline = AnalysisPipeline(detector, recognizer, matcher)

    print(f"Connecting to Kafka broker at {config.KAFKA_BROKER}...")
    consumer = KafkaConsumer(
        config.KAFKA_TOPIC,
        config.KAFKA_EMBEDDING_TOPIC,
        bootstrap_servers=[config.KAFKA_BROKER],
        auto_offset_reset="earliest",
        enable_auto_commit=False,
        group_id=config.KAFKA_CONSUMER_GROUP,
        value_deserializer=lambda x: json.loads(x.decode("utf-8")),
    )

    print("Worker is ready. Waiting for messages...")
    for message in consumer:
        event = message.value
        if event.get("eventType") == "PRODUCT_IMAGE_EMBEDDING":
            try:
                process_embedding_event(event, recognizer)
            except Exception:
                traceback.print_exc()
                consumer.close(autocommit=False)
                raise
            consumer.commit(
                {
                    TopicPartition(message.topic, message.partition): OffsetAndMetadata(
                        message.offset + 1, ""
                    )
                }
            )
            print(f"Embedding {event.get('embeddingId')} persisted successfully.")
            continue
        session_id = event.get("sessionId")
        if not session_id:
            continue
        org_id = event.get("orgId")
        if not isinstance(org_id, str) or not org_id.strip():
            raise ValueError("Inspection job is missing orgId")

        print(f"Processing session: {session_id}")
        start_time = time.time()

        try:
            report_result(session_id, "PROCESSING", org_id)
        except Exception:
            traceback.print_exc()
            consumer.close(autocommit=False)
            raise

        try:
            payload = analyze_inspection_event(event, pipeline, start_time)
        except Exception as e:
            traceback.print_exc()
            try:
                report_result(session_id, "FAILED", org_id, error_msg=str(e))
            except Exception:
                traceback.print_exc()
                # Stop before consuming/committing later offsets after a rejected callback.
                consumer.close(autocommit=False)
                raise
            consumer.commit(
                {
                    TopicPartition(message.topic, message.partition): OffsetAndMetadata(
                        message.offset + 1, ""
                    )
                }
            )
            continue

        try:
            report_result(session_id, "COMPLETED", org_id, payload)
        except Exception:
            traceback.print_exc()
            # Do not overwrite a potentially persisted completion with FAILED.
            consumer.close(autocommit=False)
            raise
        consumer.commit(
            {
                TopicPartition(message.topic, message.partition): OffsetAndMetadata(
                    message.offset + 1, ""
                )
            }
        )
        print(f"Session {session_id} persisted successfully.")


if __name__ == "__main__":
    run_worker()
