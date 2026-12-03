/*
 * Copyright 2026 youngmonkeys.org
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

package org.youngmonkeys.ezyplatform.event;

import org.youngmonkeys.ezyplatform.model.MediaModel;

import java.util.Arrays;

public class CheckMediaAccessEventSchemaFetcher
    implements EventSchemaFetcher {

    @Override
    public String getEventName() {
        return CheckMediaAccessEvent.class.getName();
    }

    @Override
    public EventSchema getSchema() {
        return EventSchema.builder()
            .description(
                "Ask handlers whether a media that the default rules deny can be accessed."
            )
            .argumentSchema(
                EventSchema.DataSchema.builder()
                    .dataType(CheckMediaAccessEvent.class)
                    .name("argument")
                    .required(true)
                    .fields(
                        Arrays.asList(
                            EventSchema.DataSchema.builder()
                                .dataType(Long.class)
                                .name("byAdminId")
                                .description("The admin requesting the media, 0 if none.")
                                .example("1")
                                .build(),
                            EventSchema.DataSchema.builder()
                                .dataType(Long.class)
                                .name("byUserId")
                                .description("The user requesting the media, 0 if none.")
                                .example("1")
                                .build(),
                            EventSchema.DataSchema.builder()
                                .dataType(MediaModel.class)
                                .name("media")
                                .required(true)
                                .description("The media item being requested.")
                                .build()
                        )
                    )
                    .build()
            )
            .resultSchema(
                EventSchema.DataSchema.builder()
                    .dataType(Boolean.class)
                    .name("result")
                    .description(
                        "true to allow access, false to deny, "
                            + "null if the handler does not manage this media."
                    )
                    .build()
            )
            .build();
    }
}
