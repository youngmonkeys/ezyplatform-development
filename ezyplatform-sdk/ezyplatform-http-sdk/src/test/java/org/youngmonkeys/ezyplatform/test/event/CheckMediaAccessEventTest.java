/*
 * Copyright 2025 youngmonkeys.org
 * 
 * Licensed under the ezyplatform, Version 1.0.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     https://youngmonkeys.org/licenses/ezyplatform-1.0.0.txt
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/

package org.youngmonkeys.ezyplatform.test.event;

import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.data.CommonDataSchema;
import org.youngmonkeys.ezyplatform.event.CheckMediaAccessEvent;
import org.youngmonkeys.ezyplatform.event.CheckMediaAccessEventHandler;
import org.youngmonkeys.ezyplatform.event.CheckMediaAccessEventSchemaFetcher;
import org.youngmonkeys.ezyplatform.event.EventSchema;
import org.youngmonkeys.ezyplatform.event.MediaUploadEvent;
import org.youngmonkeys.ezyplatform.event.MediaUploadEventSchemaFetcher;
import org.youngmonkeys.ezyplatform.model.MediaModel;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.mockito.Mockito.mock;

public class CheckMediaAccessEventTest {

    @Test
    public void buildCheckMediaAccessEventTest() {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        MediaModel media = MediaModel.builder()
            .id(1L)
            .build();

        // when
        CheckMediaAccessEvent event = CheckMediaAccessEvent.builder()
            .requestArguments(requestArguments)
            .byAdminId(2L)
            .byUserId(3L)
            .media(media)
            .build();

        // then
        Asserts.assertEquals(event.getRequestArguments(), requestArguments, false);
        Asserts.assertEquals(event.getByAdminId(), 2L);
        Asserts.assertEquals(event.getByUserId(), 3L);
        Asserts.assertEquals(event.getMedia(), media, false);
    }

    @Test
    public void checkMediaAccessEventHandlerEventNameTest() {
        // given
        CheckMediaAccessEventHandler handler = new CheckMediaAccessEventHandler();

        // when
        String eventName = handler.getEventName();
        Boolean result = handler.handleEventData(
            CheckMediaAccessEvent.builder().build()
        );

        // then
        Asserts.assertEquals(eventName, CheckMediaAccessEvent.class.getName());
        Asserts.assertNull(result);
    }

    @Test
    public void checkMediaAccessEventSchemaFetcherTest() {
        // given
        CheckMediaAccessEventSchemaFetcher fetcher =
            new CheckMediaAccessEventSchemaFetcher();

        // when
        String eventName = fetcher.getEventName();
        EventSchema schema = fetcher.getSchema();

        // then
        Asserts.assertEquals(eventName, CheckMediaAccessEvent.class.getName());
        Asserts.assertEquals(
            schema.getArgumentSchema().getDataType(),
            CheckMediaAccessEvent.class
        );
        Asserts.assertTrue(schema.getArgumentSchema().isRequired());
        Asserts.assertEquals(
            fieldNames(schema.getArgumentSchema().getFields()),
            Arrays.asList("byAdminId", "byUserId", "media"),
            false
        );
        Asserts.assertEquals(
            schema.getResultSchema().getDataType(),
            Boolean.class
        );
    }

    @Test
    public void mediaUploadEventMediaUrlTest() {
        // given
        String mediaUrl = "https://example.com/a.png";

        // when
        MediaUploadEvent event = MediaUploadEvent.builder()
            .mediaUrl(mediaUrl)
            .build();
        MediaUploadEvent eventWithoutUrl = MediaUploadEvent.builder()
            .build();

        // then
        Asserts.assertEquals(event.getMediaUrl(), mediaUrl);
        Asserts.assertNull(eventWithoutUrl.getMediaUrl());
    }

    @Test
    public void mediaUploadEventSchemaHasMediaUrlFieldTest() {
        // given
        MediaUploadEventSchemaFetcher fetcher = new MediaUploadEventSchemaFetcher();

        // when
        EventSchema schema = fetcher.getSchema();

        // then
        CommonDataSchema mediaUrlField = schema
            .getArgumentSchema()
            .getFields()
            .stream()
            .filter(it -> "mediaUrl".equals(it.getName()))
            .findFirst()
            .orElse(null);
        Asserts.assertNotNull(mediaUrlField);
        Asserts.assertEquals(mediaUrlField.getDataType(), String.class);
        Asserts.assertNotNull(mediaUrlField.getDescription());
    }

    private static List<String> fieldNames(List<CommonDataSchema> fields) {
        return fields
            .stream()
            .map(CommonDataSchema::getName)
            .collect(Collectors.toList());
    }
}
