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

package org.youngmonkeys.ezyplatform.manager;

import com.tvd12.ezyhttp.core.codec.SingletonStringDeserializer;
import org.youngmonkeys.ezyplatform.service.SettingService;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyLists.combine;
import static com.tvd12.ezyfox.io.EzyStrings.isBlank;

public class MediaStatusManager {

    private final SettingService settingService;
    private final Set<String> publicMediaStatuses =
        ConcurrentHashMap.newKeySet();
    private final String additionalPublicMediaStatusesSettingKey;

    public MediaStatusManager(
        SettingService settingService,
        String additionalPublicMediaStatusesSettingKey,
        Collection<String> defaultPublicStatuses
    ) {
        this.settingService = settingService;
        this.addPublicStatuses(
            defaultPublicStatuses
        );
        this.additionalPublicMediaStatusesSettingKey =
            additionalPublicMediaStatusesSettingKey;
        this.settingService.addValueConverter(
            additionalPublicMediaStatusesSettingKey,
            v -> SingletonStringDeserializer
                .getInstance()
                .deserialize(v, Set.class)
        );
        this.settingService.scheduleCacheValue(
            additionalPublicMediaStatusesSettingKey
        );
    }

    public void addPublicStatuses(String... publicStatuses) {
        this.addPublicStatuses(
            Arrays.asList(publicStatuses)
        );
    }

    public void addPublicStatuses(
        Collection<String> publicStatuses
    ) {
        this.publicMediaStatuses.addAll(publicStatuses);
    }

    public boolean isPublicStatus(String status) {
        if (isBlank(status)) {
            return false;
        }
        if (publicMediaStatuses.contains(status)) {
            return true;
        }
        return getAdditionalPublicMediaStatuses()
            .contains(status);
    }

    public Set<String> getPublicStatuses() {
        Set<String> answer = new HashSet<>(publicMediaStatuses);
        answer.addAll(getAdditionalPublicMediaStatuses());
        return answer;
    }

    @SuppressWarnings("unchecked")
    public List<String> getSortedPublicStatuses() {
        return combine(
            publicMediaStatuses,
            getAdditionalPublicMediaStatuses()
        )
            .stream()
            .distinct()
            .sorted()
            .collect(Collectors.toList());
    }

    private Set<String> getAdditionalPublicMediaStatuses() {
        return settingService.getCachedValue(
            additionalPublicMediaStatusesSettingKey,
            Collections.emptySet()
        );
    }
}
