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

package org.youngmonkeys.ezyplatform.service;

import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;
import org.youngmonkeys.ezyplatform.util.AccessTokens;

public class DefaultAdminAccessTokenService
    implements AdminAccessTokenService {

    private final SettingService settingService;

    public DefaultAdminAccessTokenService(
        SettingService settingService
    ) {
        this.settingService = settingService;
    }

    @Override
    public String generateAccessToken(long adminId) {
        return AccessTokens.generateAccessToken(
            "admin",
            adminId
        );
    }

    @Override
    public AccessTokenStorageMode getAccessTokenStorageMode() {
        return settingService.getAccessTokenStorageMode();
    }

    @Override
    public long extractAdminId(String accessToken) {
        return AccessTokens.extractSourceId(accessToken);
    }
}
