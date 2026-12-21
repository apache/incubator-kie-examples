/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.acme.travel.tests.messaging.springboot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.acme.travel.Traveller;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.kie.kogito.test.springboot.kafka.KafkaTestClient;
import org.kie.kogito.testcontainers.springboot.KafkaSpringBootTestResource;
import org.kie.kogito.tests.KogitoKafkaQuickstartSpringbootApplication;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.cloudevents.core.builder.CloudEventBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = KogitoKafkaQuickstartSpringbootApplication.class)
@ContextConfiguration(initializers = KafkaSpringBootTestResource.class)
public class MessagingIT {

    public static final String TOPIC_PRODUCER = "travellers";
    public static final String TOPIC_CONSUMER = "processedtravellers";
    private static Logger LOGGER = LoggerFactory.getLogger(MessagingIT.class);

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KafkaTestClient kafkaClient;

    @Test
    public void testProcess() throws InterruptedException, JsonProcessingException {
        objectMapper.configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, true);

        // Keep parsing and assertions on the test thread so JUnit reports the original failure.
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        kafkaClient.consume(TOPIC_CONSUMER, messages::add);

        Map<String, Traveller> expected = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            Traveller traveller = new Traveller("Name" + i, "LastName" + i, "email" + i, "Nationality" + i);
            expected.put(traveller.getEmail(), traveller);
            kafkaClient.produce(generateCloudEvent(traveller), TOPIC_PRODUCER);
        }

        // A redelivery must not count as a response for another traveller.
        Set<String> pending = new HashSet<>(expected.keySet());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!pending.isEmpty()) {
            long remaining = deadline - System.nanoTime();
            String message = remaining > 0 ? messages.poll(remaining, TimeUnit.NANOSECONDS) : null;
            assertNotNull(message, () -> "Missing travellers: " + pending);
            LOGGER.info("Received from kafka: {}", message);
            Traveller received = objectMapper.treeToValue(objectMapper.readTree(message).required("data").requireNonNull(), Traveller.class);
            Traveller sent = expected.get(received.getEmail());
            assertNotNull(sent, () -> "Unexpected traveller: " + received);
            assertEquals(sent.getFirstName(), received.getFirstName());
            assertEquals(sent.getLastName(), received.getLastName());
            assertEquals(sent.getNationality(), received.getNationality());
            assertTrue(received.isProcessed());
            pending.remove(received.getEmail());
        }
    }

    private String generateCloudEvent(Traveller traveller) {
        assertFalse(traveller.isProcessed());
        try {
            return objectMapper.writeValueAsString(CloudEventBuilder.v1()
                    .withId(UUID.randomUUID().toString())
                    .withSource(URI.create(""))
                    //Start message event name in handle-travellers.bpmn
                    .withType("travellers")
                    .withTime(OffsetDateTime.now())
                    .withData(objectMapper.writeValueAsString(traveller).getBytes())
                    .build());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @AfterEach
    public void stop() {
        Optional.ofNullable(kafkaClient).ifPresent(KafkaTestClient::shutdown);
    }
}
