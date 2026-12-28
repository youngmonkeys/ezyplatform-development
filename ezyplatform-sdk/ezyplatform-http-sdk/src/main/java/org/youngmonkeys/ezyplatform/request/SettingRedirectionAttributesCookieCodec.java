/*
 * Copyright 2022 youngmonkeys.org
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

package org.youngmonkeys.ezyplatform.request;

import com.tvd12.ezyhttp.server.core.request.RedirectionAttributesCookieCodec;
import org.youngmonkeys.ezyplatform.service.SettingService;

import java.nio.charset.StandardCharsets;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;

public class SettingRedirectionAttributesCookieCodec
    extends RedirectionAttributesCookieCodec {

    private final String settingName;
    private final SettingService settingService;

    public SettingRedirectionAttributesCookieCodec(
        SettingService settingService,
        String settingName
    ) {
        super(null);
        this.settingName = settingName;
        this.settingService = settingService;
        settingService.addValueConverter(
            settingName,
            value -> toSecretKey(settingService.decryptValue(value))
        );
        settingService.scheduleCacheValue(settingName);
    }

    private byte[] toSecretKey(String secret) {
        return isBlank(secret)
            ? null
            : secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected byte[] getSecretKey() {
        byte[] secretKey = settingService.getCachedValue(settingName);
        return secretKey == null ? super.getSecretKey() : secretKey;
    }
}
