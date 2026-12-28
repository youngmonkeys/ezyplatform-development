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

package org.youngmonkeys.ezyplatform.test.service;

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStorageMode;
import org.youngmonkeys.ezyplatform.service.DefaultUserAccessTokenService;
import org.youngmonkeys.ezyplatform.service.UserAccessTokenService;
import org.youngmonkeys.ezyplatform.service.SettingService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.mockito.Mockito.when;

public class DefaultUserAccessTokenServiceTest {

    @Test
    public void getAccessTokenStorageModeTest() {
        // given
        SettingService settingService = mock(SettingService.class);
        when(settingService.getAccessTokenStorageMode())
            .thenReturn(AccessTokenStorageMode.PLAIN);
        DefaultUserAccessTokenService instance =
            new DefaultUserAccessTokenService(settingService);

        // when
        AccessTokenStorageMode actual = instance.getAccessTokenStorageMode();

        // then
        Asserts.assertEquals(actual, AccessTokenStorageMode.PLAIN);
    }

    @Test
    public void defaultAccessTokenStorageModeTest() {
        // given
        UserAccessTokenService instance = new UserAccessTokenService() {
            @Override
            public String generateAccessToken(long userId) {
                return null;
            }

            @Override
            public long extractUserId(String accessToken) {
                return 0;
            }
        };

        // when
        AccessTokenStorageMode actual = instance.getAccessTokenStorageMode();

        // then
        Asserts.assertEquals(actual, AccessTokenStorageMode.HASH);
    }

    @Test
    public void generateAndExtractAccessTokenTest() {
        // given
        SettingService settingService = mock(SettingService.class);
        DefaultUserAccessTokenService instance =
            new DefaultUserAccessTokenService(settingService);

        // when
        String accessToken = instance.generateAccessToken(10L);
        String otherAccessToken = instance.generateAccessToken(10L);

        // then
        Asserts.assertEquals(instance.extractUserId(accessToken), 10L);
        Asserts.assertNotEquals(accessToken, otherAccessToken);
        verifyZeroInteractions(settingService);
    }

    @Test
    public void extractIdOfInvalidAccessTokenTest() {
        // given
        DefaultUserAccessTokenService instance =
            new DefaultUserAccessTokenService(mock(SettingService.class));

        // when
        // then
        for (String token : new String[] {null, "", "abc", "x_abc", "-1_abc"}) {
            Asserts.assertEquals(instance.extractUserId(token), 0L);
        }
    }
}
